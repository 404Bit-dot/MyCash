package com.mycash.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiChatRequest(
        @NotBlank @Size(max = 4000) String message,
        /** 可选，格式 yyyy-MM，将把该月统计摘要一并提供给模型 */
        @Size(max = 7) String contextMonth,
        /** DEEP：深度分析（较慢）；FAST：快速（默认），使用 Flash 档模型 */
        @Size(max = 8) String mode) {}
