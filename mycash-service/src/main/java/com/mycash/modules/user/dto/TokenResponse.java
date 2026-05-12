package com.mycash.modules.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "令牌响应")
public record TokenResponse(
        @Schema(description = "访问令牌，调用受保护接口时 Authorization: Bearer {accessToken}")
                String accessToken,
        @Schema(description = "刷新令牌，用于 /auth/refresh") String refreshToken,
        @Schema(description = "固定为 Bearer", example = "Bearer") String tokenType,
        @Schema(description = "accessToken 剩余有效时间（秒）") long expiresIn) {}
