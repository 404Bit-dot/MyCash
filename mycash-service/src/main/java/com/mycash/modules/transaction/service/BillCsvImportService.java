package com.mycash.modules.transaction.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mycash.modules.transaction.dto.ImportResultResponse;
import com.mycash.modules.transaction.entity.Transaction;
import com.mycash.modules.transaction.mapper.TransactionMapper;
import com.mycash.modules.transaction.support.BillCategoryResolver;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class BillCsvImportService {

    private static final ZoneId CN = ZoneId.of("Asia/Shanghai");

    /** 与 Excel 展示一致（金额、日期本地格式），便于解析「¥12.34」等 */
    private static final DataFormatter CELL_FORMAT = new DataFormatter(Locale.CHINA);

    /** 支付宝常见：2026/5/8 14:16（月日可一位、无秒）；亦兼容带秒与两位月日 */
    private static final List<DateTimeFormatter> TIME_FORMATTERS =
            List.of(
                    DateTimeFormatter.ofPattern("yyyy/M/d H:mm"),
                    DateTimeFormatter.ofPattern("yyyy/M/d HH:mm"),
                    DateTimeFormatter.ofPattern("yyyy/M/d H:mm:ss"),
                    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
                    DateTimeFormatter.ofPattern("yyyy/MM/dd H:mm:ss"),
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

    private final TransactionMapper transactionMapper;
    private final ObjectMapper objectMapper;

    @Transactional
    public ImportResultResponse importAlipay(MultipartFile file, long userId) throws IOException {
        byte[] b = file.getBytes();
        String name = file.getOriginalFilename();
        boolean sheet =
                isZipMagic(b)
                        || isOleMagic(b)
                        || (name != null
                                && (name.toLowerCase(Locale.ROOT).endsWith(".xlsx")
                                        || name.toLowerCase(Locale.ROOT).endsWith(".xls")));
        if (sheet) {
            return importAlipaySheet(b, userId);
        }
        List<String> lines = decodeAlipayLines(b);
        int header = findHeaderRowAlipay(lines);
        if (header < 0) {
            return new ImportResultResponse(
                    0,
                    0,
                    0,
                    List.of("未识别为 Excel 时按文本解析失败：未找到支付宝账单表头（需含交易时间、订单号、金额及收/支或账务类型等列）。支持 CSV（UTF-8／GBK）与 xlsx／xls"));
        }
        return persistRecords(parseRecords(lines, header), userId, "ALIPAY", this::mapAlipayRow);
    }

    @Transactional
    public ImportResultResponse importWechat(MultipartFile file, long userId) throws IOException {
        byte[] b = file.getBytes();
        String original = file.getOriginalFilename();
        boolean spreadsheet =
                (original != null
                                && (original.toLowerCase(Locale.ROOT).endsWith(".xlsx")
                                        || original.toLowerCase(Locale.ROOT).endsWith(".xls")))
                        || isZipMagic(b)
                        || isOleMagic(b);
        if (spreadsheet) {
            return importWechatXlsx(b, userId);
        }
        int start = 0;
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xEF
                && (b[1] & 0xFF) == 0xBB
                && (b[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        String text = new String(b, start, b.length - start, StandardCharsets.UTF_8);
        List<String> lines = text.lines().toList();
        int header = findHeaderRowWechat(lines);
        if (header < 0) {
            return new ImportResultResponse(
                    0,
                    0,
                    0,
                    List.of("未找到含「交易时间」与「交易单号」的表头行，请确认是微信账单 CSV 或官方导出的 xlsx"));
        }
        return persistRecords(parseRecords(lines, header), userId, "WECHAT", this::mapWechatRow);
    }

    /**
     * 微信支付「账单流水」默认导出为 xlsx；表头与 CSV 版一致，前有若干说明行。
     */
    private ImportResultResponse importWechatXlsx(byte[] bytes, long userId) throws IOException {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            int headerIdx = findWechatHeaderRowIndexInSheet(sheet);
            if (headerIdx < 0) {
                return new ImportResultResponse(
                        0,
                        0,
                        0,
                        List.of("未找到含「交易时间」与「交易单号」的表头行，请确认是微信支付账单 xlsx"));
            }
            List<Map<String, String>> rows = sheetToDataMaps(sheet, headerIdx);
            return persistRowMaps(rows, userId, "WECHAT", this::mapWechatCells);
        }
    }

    /** 支付宝 App／网页导出的明细表 xlsx／xls，列名与 CSV 版相近。 */
    private ImportResultResponse importAlipaySheet(byte[] bytes, long userId) throws IOException {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            Sheet sheet = wb.getSheetAt(0);
            int headerIdx = findAlipayHeaderRowIndexInSheet(sheet);
            if (headerIdx < 0) {
                return new ImportResultResponse(
                        0,
                        0,
                        0,
                        List.of(
                                "Excel 中未找到支付宝明细表头（需含：交易／付款时间、订单号类列、金额列及收／支或账务类型）。请确认是「交易记录／账单」导出"));
            }
            List<Map<String, String>> rows = sheetToDataMaps(sheet, headerIdx);
            return persistRowMaps(rows, userId, "ALIPAY", this::mapAlipayCells);
        }
    }

    /**
     * 将首个工作表中「表头行」以下的数据转为按列名的 Map；空表头列名会占位，避免列错位，与 CSV 侧逻辑一致。
     */
    private List<Map<String, String>> sheetToDataMaps(Sheet sheet, int headerIdx) {
        Row header = sheet.getRow(headerIdx);
        if (header == null) {
            return List.of();
        }
        int lastRow = sheet.getLastRowNum();
        int width = Math.max((int) header.getLastCellNum(), 1);
        for (int scan = headerIdx + 1; scan <= Math.min(headerIdx + 50, lastRow); scan++) {
            Row probe = sheet.getRow(scan);
            if (probe != null) {
                width = Math.max(width, (int) probe.getLastCellNum());
            }
        }
        List<String> headerNames = new ArrayList<>(width);
        Set<String> seen = new HashSet<>();
        for (int c = 0; c < width; c++) {
            String raw = getCellString(header.getCell(c)).replace("\uFEFF", "").trim();
            String h = raw;
            if (h.isEmpty()) {
                h = "__empty_" + c;
            } else if (!seen.add(h)) {
                h = h + "_" + c;
            }
            headerNames.add(h);
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = headerIdx + 1; r <= lastRow; r++) {
            Row dataRow = sheet.getRow(r);
            if (dataRow == null) {
                continue;
            }
            Map<String, String> m = new LinkedHashMap<>();
            boolean any = false;
            for (int c = 0; c < headerNames.size(); c++) {
                String v = getCellString(dataRow.getCell(c));
                if (v != null && !v.isBlank()) {
                    any = true;
                }
                m.put(headerNames.get(c), v);
            }
            if (any) {
                rows.add(m);
            }
        }
        return rows;
    }

    private static boolean isZipMagic(byte[] b) {
        return b != null
                && b.length >= 4
                && b[0] == 'P'
                && b[1] == 'K'
                && b[2] == 3
                && b[3] == 4;
    }

    /** 旧版 .xls（OLE2）魔数 */
    private static boolean isOleMagic(byte[] b) {
        return b != null
                && b.length >= 4
                && (b[0] & 0xFF) == 0xD0
                && (b[1] & 0xFF) == 0xCF
                && (b[2] & 0xFF) == 0x11
                && (b[3] & 0xFF) == 0xE0;
    }

    private static int findWechatHeaderRowIndexInSheet(Sheet sheet) {
        for (int i = 0; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            String L = rowToConcatText(row);
            if (L.contains("交易时间") && L.contains("交易单号") && L.contains("收") && L.contains("支")) {
                return i;
            }
        }
        return -1;
    }

    private static int findAlipayHeaderRowIndexInSheet(Sheet sheet) {
        for (int i = 0; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            if (isAlipayHeaderLine(rowToConcatText(row))) {
                return i;
            }
        }
        return -1;
    }

    private static String rowToConcatText(Row row) {
        StringBuilder line = new StringBuilder();
        int last = Math.max((int) row.getLastCellNum(), 0);
        for (int c = 0; c < last; c++) {
            line.append(getCellString(row.getCell(c)));
        }
        return line.toString();
    }

    private static String getCellString(Cell cell) {
        if (cell == null) {
            return "";
        }
        return CELL_FORMAT.formatCellValue(cell).trim();
    }

    private ImportResultResponse persistRowMaps(
            List<Map<String, String>> rows,
            long userId,
            String source,
            RowMapFromSheet builder) {
        int imported = 0;
        int skippedDup = 0;
        int skippedInv = 0;
        List<String> errors = new ArrayList<>();
        Instant now = Instant.now();
        for (Map<String, String> m : rows) {
            Transaction row = builder.build(m, userId, source, now);
            if (row == null) {
                skippedInv++;
                continue;
            }
            if (transactionMapper.countByUserIdAndTransactionNo(userId, row.getTransactionNo()) > 0) {
                skippedDup++;
                continue;
            }
            transactionMapper.insert(row);
            imported++;
        }
        return new ImportResultResponse(imported, skippedDup, skippedInv, errors);
    }

    @FunctionalInterface
    private interface RowMapFromSheet {
        Transaction build(Map<String, String> row, long userId, String source, Instant now);
    }

    /**
     * 新版支付宝网页导出多为 UTF-8（可带 BOM）；旧版客户端多为 GBK。按表头探测编码。
     */
    private static List<String> decodeAlipayLines(byte[] b) {
        int start = 0;
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xEF
                && (b[1] & 0xFF) == 0xBB
                && (b[2] & 0xFF) == 0xBF) {
            start = 3;
        }
        String utf8 = new String(b, start, b.length - start, StandardCharsets.UTF_8);
        List<String> utf8Lines = utf8.lines().toList();
        if (findHeaderRowAlipay(utf8Lines) >= 0) {
            return utf8Lines;
        }
        return new String(b, start, b.length - start, Charset.forName("GBK")).lines().toList();
    }

    private static int findHeaderRowAlipay(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            if (isAlipayHeaderLine(lines.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 兼容：网页/客户端 CSV、部分表格含「付款时间」「账务类型」「商户单号」等列名变体。
     */
    private static boolean isAlipayHeaderLine(String line) {
        if (line == null || line.isBlank()) {
            return false;
        }
        boolean time = line.contains("交易时间") || line.contains("付款时间") || line.contains("发生时间");
        boolean order =
                line.contains("交易订单号")
                        || line.contains("商家订单号")
                        || line.contains("支付宝交易号")
                        || line.contains("商户订单号")
                        || line.contains("商户单号");
        boolean money =
                line.contains("金额")
                        || line.contains("支付金额")
                        || line.contains("订单金额");
        boolean dir =
                (line.contains("收") && line.contains("支"))
                        || line.contains("收/支")
                        || line.contains("账务类型")
                        || line.contains("收支类型")
                        || line.contains("账类");
        return time && order && money && dir;
    }

    private static int findHeaderRowWechat(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String L = lines.get(i);
            if (L.contains("交易时间") && L.contains("交易单号") && (L.contains("收") && L.contains("支"))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 支付宝等导出常在表尾多一个逗号，产生「空表头」；Commons CSV 的 setHeader() 不允许空名。
     * 先单独解析表头行，空列名改为占位符，再用手动表头解析数据区。
     */
    private List<CSVRecord> parseRecords(List<String> lines, int headerIdx) throws IOException {
        String headerLine = lines.get(headerIdx);
        List<String> headerNames = parseSanitizedHeaderNames(headerLine);
        if (headerNames.isEmpty()) {
            return List.of();
        }
        if (headerIdx + 1 >= lines.size()) {
            return List.of();
        }
        String body = String.join("\n", lines.subList(headerIdx + 1, lines.size()));
        try (CSVParser parser =
                CSVFormat.DEFAULT
                        .builder()
                        .setHeader(headerNames.toArray(new String[0]))
                        .setSkipHeaderRecord(false)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .setIgnoreSurroundingSpaces(true)
                        .build()
                        .parse(new StringReader(body))) {
            return parser.getRecords();
        }
    }

    private static List<String> parseSanitizedHeaderNames(String headerLine) throws IOException {
        try (CSVParser headerParser = CSVFormat.DEFAULT.parse(new StringReader(headerLine))) {
            for (CSVRecord headerRow : headerParser) {
                List<String> headers = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                for (int i = 0; i < headerRow.size(); i++) {
                    String raw = headerRow.get(i);
                    String h = raw != null ? raw.trim().replace("\uFEFF", "") : "";
                    if (h.isEmpty()) {
                        h = "__empty_" + i;
                    } else if (!seen.add(h)) {
                        h = h + "_" + i;
                    }
                    headers.add(h);
                }
                return headers;
            }
        }
        return List.of();
    }

    private ImportResultResponse persistRecords(
            List<CSVRecord> records,
            long userId,
            String source,
            RowBuilder builder) {
        int imported = 0;
        int skippedDup = 0;
        int skippedInv = 0;
        List<String> errors = new ArrayList<>();
        Instant now = Instant.now();
        for (CSVRecord r : records) {
            if (!r.isConsistent()) {
                skippedInv++;
                addErr(errors, "列数不一致的行已跳过");
                continue;
            }
            Transaction row = builder.build(r, userId, source, now);
            if (row == null) {
                skippedInv++;
                continue;
            }
            if (transactionMapper.countByUserIdAndTransactionNo(userId, row.getTransactionNo()) > 0) {
                skippedDup++;
                continue;
            }
            transactionMapper.insert(row);
            imported++;
        }
        return new ImportResultResponse(imported, skippedDup, skippedInv, errors);
    }

    private void addErr(List<String> errors, String msg) {
        if (errors.size() < 8) {
            errors.add(msg);
        }
    }

    private Transaction mapAlipayRow(CSVRecord r, long userId, String source, Instant now) {
        return mapAlipayCells(csvRecordToMap(r), userId, source, now);
    }

    /**
     * 支付宝字段多版本别名：网页/客户端/Excel 导出列名不完全一致，用「列名包含」匹配首个非空值。
     */
    private Transaction mapAlipayCells(Map<String, String> row, long userId, String source, Instant now) {
        String timeStr =
                firstNonBlankString(
                        cellMap(row, "交易时间"),
                        cellMap(row, "付款时间"),
                        cellMap(row, "发生时间"));
        if (isInvalidOrSummary(timeStr)) {
            return null;
        }
        Instant txTime = parseTime(timeStr);
        if (txTime == null) {
            return null;
        }
        String flowNo =
                firstNonBlankString(
                        cellExact(row, "支付宝交易号"),
                        cellExact(row, "交易订单号"),
                        cellExact(row, "交易单号"),
                        cellMap(row, "支付宝交易号"),
                        cellMap(row, "交易订单号"),
                        cellMap(row, "交易单号"),
                        cellMap(row, "商家订单号"),
                        cellMap(row, "商户订单号"),
                        cellMap(row, "商户单号"));
        if (flowNo == null || flowNo.isBlank()) {
            return null;
        }
        flowNo = flowNo.trim();
        String orderNo =
                blankToNull(
                        firstNonBlankString(
                                cellExact(row, "商家订单号"),
                                cellExact(row, "商户订单号"),
                                cellExact(row, "订单号"),
                                cellMap(row, "商家订单号"),
                                cellMap(row, "商户订单号"),
                                cellMap(row, "订单号"),
                                flowNo));
        String amtStr =
                firstNonBlankString(
                        cellMap(row, "金额(元)"),
                        cellMap(row, "订单金额"),
                        cellMap(row, "支付金额"),
                        cellMap(row, "金额"));
        BigDecimal amount = parseMoney(amtStr);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String incomeExpense = alipayIncomeExpense(row);
        String direction = mapDirectionIncomeExpense(incomeExpense);
        String counterparty =
                blankToNull(
                        firstNonBlankString(
                                cellMap(row, "交易对方"),
                                cellMap(row, "对方名称"),
                                cellMap(row, "对手方"),
                                cellMap(row, "商户名称"),
                                cellMap(row, "交易对手")));
        String desc =
                blankToNull(
                        firstNonBlankString(
                                cellMap(row, "商品说明"),
                                cellMap(row, "商品名称"),
                                cellMap(row, "商品描述"),
                                cellMap(row, "说明")));
        String cat = blankToNull(cellMap(row, "交易分类"));
        if (cat == null) {
            cat = blankToNull(cellMap(row, "分类"));
        }
        if (cat != null && desc != null) {
            desc = "[" + cat + "] " + desc;
        } else if (cat != null) {
            desc = "[" + cat + "]";
        }
        String status =
                blankToNull(
                        firstNonBlankString(
                                cellExact(row, "交易状态"),
                                cellExact(row, "当前状态"),
                                cellExact(row, "状态"),
                                cellMap(row, "交易状态"),
                                cellMap(row, "当前状态"),
                                cellMap(row, "状态")));
        String flowType = inferFlowType(direction, status, counterparty, desc, cat, row);
        direction = normalizeDirection(direction, flowType, status);
        String relatedOrderNo = inferRelatedOrderNo(row, orderNo, flowType);
        Instant accountingTime = resolveAccountingTime(userId, txTime, relatedOrderNo, flowType);
        Transaction t =
                baseRow(
                        userId,
                        source,
                        flowNo,
                        orderNo,
                        relatedOrderNo,
                        txTime,
                        accountingTime,
                        counterparty,
                        desc,
                        amount,
                        direction,
                        flowType,
                        status,
                        now);
        t.setCategoryId(BillCategoryResolver.resolveAlipayTradingCategory(cat));
        applyOriginalExpenseMetadata(userId, t);
        t.setRawData(truncateRawMap(row));
        return t;
    }

    @SafeVarargs
    private static String firstNonBlankString(String... vals) {
        if (vals == null) {
            return null;
        }
        for (String s : vals) {
            if (s != null && !s.isBlank()) {
                return s;
            }
        }
        return null;
    }

    private Transaction mapWechatRow(CSVRecord r, long userId, String source, Instant now) {
        return mapWechatCells(csvRecordToMap(r), userId, source, now);
    }

    private static Map<String, String> csvRecordToMap(CSVRecord r) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String name : r.getParser().getHeaderNames()) {
            if (name == null) {
                continue;
            }
            String k = name.trim().replace("\uFEFF", "");
            try {
                String v = r.get(name);
                m.put(k, v != null ? v : "");
            } catch (IllegalArgumentException ignored) {
            }
        }
        return m;
    }

    private Transaction mapWechatCells(Map<String, String> row, long userId, String source, Instant now) {
        String timeStr = cellMap(row, "交易时间");
        if (isInvalidOrSummary(timeStr)) {
            return null;
        }
        Instant txTime = parseTime(timeStr);
        if (txTime == null) {
            return null;
        }
        String flowNo = firstNonBlank(cellMap(row, "交易单号"), cellMap(row, "商户单号"));
        if (flowNo == null || flowNo.isBlank()) {
            return null;
        }
        flowNo = flowNo.trim();
        String orderNo = blankToNull(firstNonBlank(cellMap(row, "商户单号"), flowNo));
        String amtStr = cellMap(row, "金额(元)");
        if (amtStr == null) {
            amtStr = cellMap(row, "金额");
        }
        BigDecimal amount = parseMoney(amtStr);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String incomeExpense = cellMap(row, "收/支");
        String direction = mapDirectionIncomeExpense(incomeExpense);
        String counterparty = blankToNull(cellMap(row, "交易对方"));
        String type = blankToNull(cellMap(row, "交易类型"));
        String goods = blankToNull(cellMap(row, "商品"));
        String desc = goods;
        if (type != null && goods != null) {
            desc = "[" + type + "] " + goods;
        } else if (type != null) {
            desc = "[" + type + "]";
        }
        String status = blankToNull(cellMap(row, "当前状态"));
        if (status == null) {
            status = blankToNull(cellMap(row, "交易状态"));
        }
        String flowType = inferFlowType(direction, status, counterparty, desc, type, row);
        direction = normalizeDirection(direction, flowType, status);
        String relatedOrderNo = inferRelatedOrderNo(row, orderNo, flowType);
        Instant accountingTime = resolveAccountingTime(userId, txTime, relatedOrderNo, flowType);
        Transaction t =
                baseRow(
                        userId,
                        source,
                        flowNo,
                        orderNo,
                        relatedOrderNo,
                        txTime,
                        accountingTime,
                        counterparty,
                        desc,
                        amount,
                        direction,
                        flowType,
                        status,
                        now);
        t.setCategoryId(BillCategoryResolver.resolveWechatTradeType(type));
        applyOriginalExpenseMetadata(userId, t);
        t.setRawData(truncateRawMap(row));
        return t;
    }

    private static String cellMap(Map<String, String> row, String headerFragment) {
        if (row == null || row.isEmpty()) {
            return null;
        }
        for (var e : row.entrySet()) {
            String name = e.getKey();
            if (name == null) {
                continue;
            }
            String trimmed = name.trim().replace("\uFEFF", "");
            if (trimmed.contains(headerFragment)) {
                String v = e.getValue();
                return v;
            }
        }
        return null;
    }

    private static String alipayIncomeExpense(Map<String, String> row) {
        return firstNonBlankString(
                cellExact(row, "收/支"),
                cellExact(row, "收支"),
                cellExact(row, "收支类型"),
                cellExact(row, "账务类型"),
                cellExact(row, "账类"),
                cellMap(row, "收/支"),
                cellMap(row, "收支"),
                cellMap(row, "收支类型"),
                cellMap(row, "账务类型"),
                cellMap(row, "账类"));
    }

    private static String cellExact(Map<String, String> row, String headerName) {
        if (row == null || row.isEmpty()) {
            return null;
        }
        for (var e : row.entrySet()) {
            String name = e.getKey();
            if (name == null) {
                continue;
            }
            String trimmed = name.trim().replace("\uFEFF", "");
            if (trimmed.equals(headerName)) {
                return e.getValue();
            }
        }
        return null;
    }

    private String truncateRawMap(Map<String, String> m) {
        try {
            String json = objectMapper.writeValueAsString(m);
            if (json.length() > 4000) {
                return json.substring(0, 4000) + "...";
            }
            return json;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return null;
        }
    }

    private static Transaction baseRow(
            long userId,
            String source,
            String no,
            String orderNo,
            String relatedOrderNo,
            Instant txTime,
            Instant accountingTime,
            String counterparty,
            String description,
            BigDecimal amount,
            String direction,
            String flowType,
            String status,
            Instant now) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        t.setSource(source);
        t.setTransactionNo(no);
        t.setOrderNo(orderNo);
        t.setRelatedOrderNo(relatedOrderNo);
        t.setTransactionTime(txTime);
        t.setAccountingTime(accountingTime != null ? accountingTime : txTime);
        t.setCounterparty(counterparty);
        t.setDescription(description);
        t.setAmount(amount);
        t.setDirection(direction);
        t.setFlowType(flowType);
        t.setStatus(status);
        t.setCreatedAt(now);
        return t;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a;
        }
        return b;
    }

    private static String blankToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static boolean isInvalidOrSummary(String timeStr) {
        if (timeStr == null) {
            return true;
        }
        String t = timeStr.trim();
        if (t.isEmpty()) {
            return true;
        }
        String lower = t.toLowerCase(Locale.ROOT);
        if (t.contains("导出") || t.contains("明细") || t.startsWith("总")) {
            return true;
        }
        if (lower.contains("count") || t.contains("本对账")) {
            return true;
        }
        return false;
    }

    private static String mapDirectionIncomeExpense(String raw) {
        if (raw == null) {
            return "NEUTRAL";
        }
        String v = raw.trim();
        if ("收入".equals(v)) {
            return "INCOME";
        }
        if ("支出".equals(v)) {
            return "EXPENSE";
        }
        if ("不计收支".equals(v) || "/".equals(v) || "neutral".equalsIgnoreCase(v)) {
            return "NEUTRAL";
        }
        return "NEUTRAL";
    }

    private Instant resolveAccountingTime(long userId, Instant txTime, String relatedOrderNo, String flowType) {
        if (!"REFUND".equals(flowType) || relatedOrderNo == null || relatedOrderNo.isBlank()) {
            return txTime;
        }
        Transaction original = transactionMapper.selectExpenseByOrderNo(userId, relatedOrderNo);
        if (original == null) {
            return txTime;
        }
        return original.getAccountingTime() != null ? original.getAccountingTime() : original.getTransactionTime();
    }

    private void applyOriginalExpenseMetadata(long userId, Transaction row) {
        if (!"REFUND".equals(row.getFlowType())
                || row.getRelatedOrderNo() == null
                || row.getRelatedOrderNo().isBlank()) {
            return;
        }
        Transaction original = transactionMapper.selectExpenseByOrderNo(userId, row.getRelatedOrderNo());
        if (original == null) {
            return;
        }
        if (row.getCategoryId() == null) {
            row.setCategoryId(original.getCategoryId());
        }
        if (row.getAccountingTime() == null || row.getAccountingTime().equals(row.getTransactionTime())) {
            row.setAccountingTime(original.getAccountingTime() != null ? original.getAccountingTime() : original.getTransactionTime());
        }
    }

    private static String normalizeDirection(String direction, String flowType, String status) {
        if (isVoidStatus(status) || "NEUTRAL".equals(flowType)) {
            return "NEUTRAL";
        }
        if ("REFUND".equals(flowType)) {
            return "INCOME";
        }
        return direction;
    }

    private static String inferFlowType(
            String direction, String status, String counterparty, String description, String categoryOrType, Map<String, String> row) {
        if (isVoidStatus(status)) {
            return "NEUTRAL";
        }
        String haystack =
                String.join(
                        " ",
                        safe(status),
                        safe(counterparty),
                        safe(description),
                        safe(categoryOrType),
                        row != null ? row.toString() : "");
        if (haystack.contains("退款") || haystack.contains("退回") || haystack.contains("冲正")) {
            return "REFUND";
        }
        if ("NEUTRAL".equals(direction)) {
            return "NEUTRAL";
        }
        return "EXPENSE".equals(direction) ? "PAYMENT" : "OTHER";
    }

    private static String inferRelatedOrderNo(Map<String, String> row, String orderNo, String flowType) {
        if (!"REFUND".equals(flowType)) {
            return null;
        }
        String explicit =
                blankToNull(
                        firstNonBlankString(
                                cellExact(row, "原交易订单号"),
                                cellExact(row, "原商家订单号"),
                                cellExact(row, "原商户订单号"),
                                cellExact(row, "原订单号"),
                                cellExact(row, "原交易号"),
                                cellMap(row, "原交易订单号"),
                                cellMap(row, "原商家订单号"),
                                cellMap(row, "原商户订单号"),
                                cellMap(row, "原订单号"),
                                cellMap(row, "原交易号")));
        if (explicit != null) {
            return explicit;
        }
        if (orderNo == null || orderNo.isBlank()) {
            return null;
        }
        String trimmed = orderNo.trim();
        int underscore = trimmed.indexOf('_');
        if (underscore > 0) {
            return trimmed.substring(0, underscore);
        }
        return trimmed;
    }

    private static boolean isVoidStatus(String status) {
        if (status == null || status.isBlank()) {
            return false;
        }
        String s = status.trim();
        return s.contains("关闭")
                || s.contains("失败")
                || s.contains("撤销")
                || s.contains("取消")
                || s.contains("作废")
                || s.contains("超时");
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }

    private Instant parseTime(String raw) {
        String t = raw.trim();
        for (DateTimeFormatter f : TIME_FORMATTERS) {
            try {
                LocalDateTime ldt = LocalDateTime.parse(t, f);
                return ldt.atZone(CN).toInstant();
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    private BigDecimal parseMoney(String raw) {
        if (raw == null) {
            return null;
        }
        String s =
                raw.trim()
                        .replace("¥", "")
                        .replace("￥", "")
                        .replace(",", "")
                        .replace(" ", "");
        if (s.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @FunctionalInterface
    private interface RowBuilder {
        Transaction build(CSVRecord r, long userId, String source, Instant now);
    }
}
