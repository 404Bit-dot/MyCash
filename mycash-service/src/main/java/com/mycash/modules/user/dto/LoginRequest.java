package com.mycash.modules.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "登录请求")
public record LoginRequest(
        @Schema(example = "zhangsan") @NotBlank(message = "用户名不能为空") String username,
        @Schema(example = "password12") @NotBlank(message = "密码不能为空") String password) {}
