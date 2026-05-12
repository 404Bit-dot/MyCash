package com.mycash.modules.user.dto;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "用户基本信息")
public record UserResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "zhangsan") String username,
        @Schema(example = "张三") String nickname,
        @Schema(description = "注册时间") Instant createdAt) {}
