package com.mycash.config;

import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Spring AI 在 API Key 为空时仍会创建 OpenAI 相关 Bean 导致启动失败。主应用排除 {@link
 * OpenAiChatAutoConfiguration}，仅当 {@code spring.ai.openai.api-key} 非空时再导入聊天自动配置。
 */
@Configuration
@Conditional(OpenAiChatOptionalConfig.OnNonBlankOpenAiApiKey.class)
@Import(OpenAiChatAutoConfiguration.class)
public class OpenAiChatOptionalConfig {

    static final class OnNonBlankOpenAiApiKey implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String k = context.getEnvironment().getProperty("spring.ai.openai.api-key");
            return k != null && !k.isBlank();
        }
    }
}
