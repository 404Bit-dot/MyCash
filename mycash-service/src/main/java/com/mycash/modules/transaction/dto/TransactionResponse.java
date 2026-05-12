package com.mycash.modules.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "消费记录")
public record TransactionResponse(
        @Schema(example = "1") long id,
        @Schema(example = "ALIPAY") String source,
        @Schema(example = "2024xxxx") String transactionNo,
        @Schema(description = "交易时间") Instant transactionTime,
        Long categoryId,
        String counterparty,
        String description,
        BigDecimal amount,
        @Schema(example = "EXPENSE") String direction,
        String status,
        @Schema(description = "创建时间") Instant createdAt) {}
