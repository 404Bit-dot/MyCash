package com.mycash.modules.transaction.controller;

import java.io.IOException;
import java.time.Instant;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.mycash.error.ApiException;
import com.mycash.modules.transaction.dto.CreateTransactionRequest;
import com.mycash.modules.transaction.dto.ImportResultResponse;
import com.mycash.modules.transaction.dto.TransactionPageResponse;
import com.mycash.modules.transaction.dto.TransactionResponse;
import com.mycash.modules.transaction.dto.UpdateTransactionRequest;
import com.mycash.modules.transaction.service.BillCsvImportService;
import com.mycash.modules.transaction.service.TransactionService;
import com.mycash.security.UserPrincipal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/transactions")
@Validated
@Tag(name = "消费记录", description = "导入账单、分页查询、手动维护")
@SecurityRequirement(name = "bearerAuth")
public class TransactionController {

    private final TransactionService transactionService;
    private final BillCsvImportService billCsvImportService;

    public TransactionController(TransactionService transactionService, BillCsvImportService billCsvImportService) {
        this.transactionService = transactionService;
        this.billCsvImportService = billCsvImportService;
    }

    @GetMapping
    @Operation(summary = "分页列表（支持来源、方向、时间、关键词）")
    public TransactionPageResponse list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String q) {
        return transactionService.list(principal, page, size, source, direction, from, to, q);
    }

    @GetMapping("/{id}")
    @Operation(summary = "单条详情")
    public TransactionResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable long id) {
        return transactionService.getById(principal, id);
    }

    @PostMapping
    @Operation(summary = "手动新增")
    public TransactionResponse create(
            @AuthenticationPrincipal UserPrincipal principal, @RequestBody @Valid CreateTransactionRequest body) {
        return transactionService.create(principal, body);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新（非空字段覆盖）")
    public TransactionResponse update(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable long id,
            @RequestBody @Valid UpdateTransactionRequest body) {
        return transactionService.update(principal, id, body);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable long id) {
        transactionService.delete(principal, id);
    }

    @PostMapping(value = "/import/alipay", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "导入支付宝账单（CSV UTF-8/GBK，或 App/网页导出的 xlsx/xls）")
    public ImportResultResponse importAlipay(
            @AuthenticationPrincipal UserPrincipal principal, @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_EMPTY", "请上传文件");
        }
        try {
            return billCsvImportService.importAlipay(file, principal.id());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_READ_ERROR", e.getMessage());
        }
    }

    @PostMapping(value = "/import/wechat", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "导入微信账单（官方 xlsx/xls 或 CSV，UTF-8 可带 BOM）")
    public ImportResultResponse importWechat(
            @AuthenticationPrincipal UserPrincipal principal, @RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FILE_EMPTY", "请上传文件");
        }
        try {
            return billCsvImportService.importWechat(file, principal.id());
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CSV_READ_ERROR", e.getMessage());
        }
    }
}
