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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
        List<String> lines = decodeAlipayLines(file.getBytes());
        int header = findHeaderRowAlipay(lines);
        if (header < 0) {
            return new ImportResultResponse(0, 0, 0, List.of("未找到含「交易时间」与订单号列的表头行，请确认是支付宝账单 CSV"));
        }
        return persistRecords(parseRecords(lines, header), userId, "ALIPAY", this::mapAlipayRow);
    }

    @Transactional
    public ImportResultResponse importWechat(MultipartFile file, long userId) throws IOException {
        byte[] b = file.getBytes();
        String original = file.getOriginalFilename();
        boolean xlsx =
                (original != null && original.toLowerCase(Locale.ROOT).endsWith(".xlsx"))
                        || isZipMagic(b);
        if (xlsx) {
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
            Row header = sheet.getRow(headerIdx);
            if (header == null) {
                return new ImportResultResponse(0, 0, 0, List.of("表头行为空"));
            }
            int lastRow = sheet.getLastRowNum();
            int width = Math.max(header.getLastCellNum(), 1);
            for (int scan = headerIdx + 1; scan <= Math.min(headerIdx + 30, lastRow); scan++) {
                Row probe = sheet.getRow(scan);
                if (probe != null) {
                    width = Math.max(width, probe.getLastCellNum());
                }
            }
            List<String> headerNames = new ArrayList<>(width);
            for (int c = 0; c < width; c++) {
                headerNames.add(getCellString(header.getCell(c)));
            }
            List<Map<String, String>> rows = new ArrayList<>();
            for (int r = headerIdx + 1; r <= lastRow; r++) {
                Row dataRow = sheet.getRow(r);
                if (dataRow == null) {
                    continue;
                }
                Map<String, String> m = new LinkedHashMap<>();
                for (int c = 0; c < headerNames.size(); c++) {
                    String hk = headerNames.get(c);
                    if (hk == null || hk.isBlank()) {
                        continue;
                    }
                    m.put(hk.trim(), getCellString(dataRow.getCell(c)));
                }
                rows.add(m);
            }
            return persistWechatMaps(rows, userId);
        }
    }

    private static boolean isZipMagic(byte[] b) {
        return b != null
                && b.length >= 4
                && b[0] == 'P'
                && b[1] == 'K'
                && b[2] == 3
                && b[3] == 4;
    }

    private static int findWechatHeaderRowIndexInSheet(Sheet sheet) {
        for (int i = 0; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            StringBuilder line = new StringBuilder();
            short last = row.getLastCellNum();
            for (int c = 0; c < last; c++) {
                line.append(getCellString(row.getCell(c)));
            }
            String L = line.toString();
            if (L.contains("交易时间") && L.contains("交易单号") && L.contains("收") && L.contains("支")) {
                return i;
            }
        }
        return -1;
    }

    private static String getCellString(Cell cell) {
        if (cell == null) {
            return "";
        }
        return CELL_FORMAT.formatCellValue(cell).trim();
    }

    private ImportResultResponse persistWechatMaps(List<Map<String, String>> rows, long userId) {
        int imported = 0;
        int skippedDup = 0;
        int skippedInv = 0;
        List<String> errors = new ArrayList<>();
        Instant now = Instant.now();
        for (Map<String, String> m : rows) {
            Transaction row = mapWechatCells(m, userId, "WECHAT", now);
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
            String L = lines.get(i);
            if (L.contains("交易时间")
                    && (L.contains("交易订单号") || L.contains("商家订单号"))
                    && (L.contains("收") && L.contains("支"))) {
                return i;
            }
        }
        return -1;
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

    private List<CSVRecord> parseRecords(List<String> lines, int headerIdx) throws IOException {
        String tail = String.join("\n", lines.subList(headerIdx, lines.size()));
        try (CSVParser parser =
                CSVFormat.DEFAULT
                        .builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .setIgnoreSurroundingSpaces(true)
                        .build()
                        .parse(new StringReader(tail))) {
            return parser.getRecords();
        }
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
        String timeStr = cell(r, "交易时间");
        if (isInvalidOrSummary(timeStr)) {
            return null;
        }
        Instant txTime = parseTime(timeStr);
        if (txTime == null) {
            return null;
        }
        String no = firstNonBlank(cell(r, "交易订单号"), cell(r, "商家订单号"));
        if (no == null || no.isBlank()) {
            return null;
        }
        no = no.trim();
        String amtStr = cell(r, "金额");
        if (amtStr == null) {
            amtStr = cell(r, "金额(元)");
        }
        BigDecimal amount = parseMoney(amtStr);
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        String incomeExpense = cell(r, "收/支");
        if (incomeExpense == null) {
            incomeExpense = cell(r, "收支");
        }
        String direction = mapDirectionIncomeExpense(incomeExpense);
        String counterparty = blankToNull(cell(r, "交易对方"));
        String desc = blankToNull(cell(r, "商品说明"));
        String cat = blankToNull(cell(r, "交易分类"));
        if (cat != null && desc != null) {
            desc = "[" + cat + "] " + desc;
        } else if (cat != null) {
            desc = "[" + cat + "]";
        }
        String status = blankToNull(cell(r, "交易状态"));
        Transaction t = baseRow(userId, source, no, txTime, counterparty, desc, amount, direction, status, now);
        t.setRawData(truncateRaw(r));
        return t;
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
        String no = firstNonBlank(cellMap(row, "交易单号"), cellMap(row, "商户单号"));
        if (no == null || no.isBlank()) {
            return null;
        }
        no = no.trim();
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
        Transaction t = baseRow(userId, source, no, txTime, counterparty, desc, amount, direction, status, now);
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
            Instant txTime,
            String counterparty,
            String description,
            BigDecimal amount,
            String direction,
            String status,
            Instant now) {
        Transaction t = new Transaction();
        t.setUserId(userId);
        t.setSource(source);
        t.setTransactionNo(no);
        t.setTransactionTime(txTime);
        t.setCounterparty(counterparty);
        t.setDescription(description);
        t.setAmount(amount);
        t.setDirection(direction);
        t.setStatus(status);
        t.setCreatedAt(now);
        return t;
    }

    private String truncateRaw(CSVRecord r) {
        try {
            String json = objectMapper.writeValueAsString(r.toMap());
            if (json.length() > 4000) {
                return json.substring(0, 4000) + "...";
            }
            return json;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            return null;
        }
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

    private String cell(CSVRecord r, String headerFragment) {
        for (String name : r.getParser().getHeaderNames()) {
            if (name == null) {
                continue;
            }
            String trimmed = name.trim().replace("\uFEFF", "");
            if (trimmed.contains(headerFragment)) {
                try {
                    return r.get(name);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return null;
    }

    @FunctionalInterface
    private interface RowBuilder {
        Transaction build(CSVRecord r, long userId, String source, Instant now);
    }
}
