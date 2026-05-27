package com.mycash.modules.category.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mycash.modules.category.dto.CategoryResponse;
import com.mycash.modules.category.entity.Category;
import com.mycash.modules.category.mapper.CategoryMapper;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/categories")
@Tag(name = "消费分类", description = "系统分类列表（用于编辑流水、统计图例）")
@SecurityRequirement(name = "bearerAuth")
public class CategoryController {

    private final CategoryMapper categoryMapper;

    public CategoryController(CategoryMapper categoryMapper) {
        this.categoryMapper = categoryMapper;
    }

    @GetMapping
    @Operation(summary = "全部分类（按排序）")
    public List<CategoryResponse> list() {
        return categoryMapper.selectAllOrdered().stream()
                .map(CategoryController::toResponse)
                .toList();
    }

    private static CategoryResponse toResponse(Category c) {
        boolean sys = c.getIsSystem() != null && c.getIsSystem();
        int sort = c.getSortOrder() != null ? c.getSortOrder() : 0;
        return new CategoryResponse(c.getId(), c.getParentId(), c.getName(), sort, sys);
    }
}
