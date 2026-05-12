package com.mycash.modules.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "刷新访问令牌")
public record RefreshRequest(
        @Schema(description = "注册/登录时返回的 refreshToken") @NotBlank(message = "refreshToken 不能为空")
                String refreshToken) {}
