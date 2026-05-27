package com.mycash.modules.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "消费分类（系统预置，可挂载到流水 categoryId）")
public record CategoryResponse(Long id, Long parentId, String name, int sortOrder, boolean isSystem) {}
