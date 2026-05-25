package com.mycash.modules.ai.dto;

import java.time.Instant;

public record AiChatResponse(
        String reply,
        Instant generatedAt,
        String disclaimer,
        String analysisMode,
        String modelUsed,
        Instant generationStartedAt,
        /** 若有 contextMonth，构建摘要耗时；否则为 0 */
        long digestBuildDurationMs,
        long llmDurationMs,
        long totalDurationMs) {}
