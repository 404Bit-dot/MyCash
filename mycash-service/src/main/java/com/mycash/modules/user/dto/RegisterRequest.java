package com.mycash.modules.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "注册请求")
public record RegisterRequest(
        @Schema(description = "登录名，3–64 位字母、数字或下划线", example = "zhangsan")
                @NotBlank(message = "用户名不能为空")
                @Pattern(
                        regexp = "^[a-zA-Z0-9_]{3,64}$",
                        message = "用户名为 3–64 位字母、数字或下划线")
                String username,
        @Schema(description = "密码，8–72 位", example = "password12")
                @NotBlank(message = "密码不能为空")
                @Size(min = 8, max = 72, message = "密码长度 8–72")
                String password,
        @Schema(description = "昵称，默认可与用户名相同", example = "张三")
                @Size(max = 64, message = "昵称最多 64 字符")
                String nickname) {}
