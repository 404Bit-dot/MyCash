package com.mycash.modules.transaction.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "分页结果")
public record TransactionPageResponse(
        List<TransactionResponse> content,
        long totalElements,
        int page,
        int size) {}
