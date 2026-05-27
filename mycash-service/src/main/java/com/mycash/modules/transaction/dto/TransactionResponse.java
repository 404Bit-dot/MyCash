package com.mycash.modules.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "消费记录")
public record TransactionResponse(
        @Schema(example = "1") long id,
        @Schema(example = "ALIPAY") String source,
        @Schema(description = "流水唯一号（兼容旧字段名）", example = "2024xxxx") String transactionNo,
        @Schema(description = "业务订单号") String orderNo,
        @Schema(description = "退款/冲正关联的原订单号") String relatedOrderNo,
        @Schema(description = "流水发生时间") Instant transactionTime,
        @Schema(description = "统计归属时间") Instant accountingTime,
        Long categoryId,
        String counterparty,
        String description,
        BigDecimal amount,
        @Schema(example = "EXPENSE") String direction,
        @Schema(description = "PAYMENT / REFUND / TRANSFER / NEUTRAL / OTHER") String flowType,
        String status,
        @Schema(description = "创建时间") Instant createdAt) {}
