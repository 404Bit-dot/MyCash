package com.mycash.modules.transaction.dto;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "手动新增消费记录")
public record CreateTransactionRequest(
        @NotNull @Schema(description = "交易发生时间") Instant transactionTime,
        @NotBlank
        @Pattern(regexp = "INCOME|EXPENSE|NEUTRAL", message = "direction 须为 INCOME、EXPENSE 或 NEUTRAL")
        @Schema(description = "INCOME / EXPENSE / NEUTRAL")
        String direction,
        @NotNull @DecimalMin(value = "0.0", inclusive = true) @Schema(description = "金额，非负数") BigDecimal amount,
        @Size(max = 255) String counterparty,
        @Size(max = 512) String description,
        @Size(max = 64) String status) {}
