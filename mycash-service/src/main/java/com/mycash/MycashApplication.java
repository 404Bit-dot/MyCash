package com.mycash;

import org.mybatis.spring.annotation.MapperScan;

import org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiAudioTranscriptionAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiImageAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiModerationAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.mycash.config.AiAnalysisProperties;
import com.mycash.config.JwtProperties;

@MapperScan("com.mycash.modules")
@SpringBootApplication(
        exclude = {
            OpenAiAudioSpeechAutoConfiguration.class,
            OpenAiAudioTranscriptionAutoConfiguration.class,
            OpenAiEmbeddingAutoConfiguration.class,
            OpenAiImageAutoConfiguration.class,
            OpenAiModerationAutoConfiguration.class,
            OpenAiChatAutoConfiguration.class
        })
@EnableConfigurationProperties({JwtProperties.class, AiAnalysisProperties.class})
public class MycashApplication {

    public static void main(String[] args) {
        SpringApplication.run(MycashApplication.class, args);
    }
}
