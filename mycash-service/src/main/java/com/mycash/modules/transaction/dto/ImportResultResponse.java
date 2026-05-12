package com.mycash.modules.transaction.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "账单导入结果")
public record ImportResultResponse(
        @Schema(description = "新写入条数") int imported,
        @Schema(description = "因单号已存在跳过") int skippedDuplicate,
        @Schema(description = "无法解析跳过") int skippedInvalid,
        @Schema(description = "最多返回若干条错误说明") List<String> errors) {}
