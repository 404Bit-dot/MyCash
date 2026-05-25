package com.mycash.modules.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "更新消费记录（仅非空字段覆盖）")
public record UpdateTransactionRequest(
        Instant transactionTime,
        @Size(max = 255) String counterparty,
        @Size(max = 512) String description,
        @DecimalMin(value = "0.0", inclusive = false) BigDecimal amount,
        @Size(max = 16) String direction,
        @Size(max = 64) String status,
        @Schema(description = "分类 id；与 clearCategory 互斥") Long categoryId,
        @Schema(description = "为 true 时清空分类") Boolean clearCategory) {}
