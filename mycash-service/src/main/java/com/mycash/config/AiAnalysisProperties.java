package com.mycash.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 深度 / 快速分析使用不同聊天模型（如 DeepSeek Pro / Flash），通过每次请求的 {@code OpenAiChatOptions}
 * 覆盖默认 {@code spring.ai.openai.chat.options.model}。
 */
@ConfigurationProperties(prefix = "mycash.ai")
public record AiAnalysisProperties(String modelDeep, String modelFast) {

    public AiAnalysisProperties {
        modelDeep =
                (modelDeep == null || modelDeep.isBlank()) ? "deepseek-v4-pro" : modelDeep.trim();
        modelFast =
                (modelFast == null || modelFast.isBlank())
                        ? "deepseek-v4-flash"
                        : modelFast.trim();
    }
}
