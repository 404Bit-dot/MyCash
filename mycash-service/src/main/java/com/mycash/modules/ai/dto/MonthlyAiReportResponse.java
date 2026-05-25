package com.mycash.modules.ai.dto;

import java.time.Instant;

public record MonthlyAiReportResponse(
        String yearMonth,
        String content,
        Instant generatedAt,
        String disclaimer,
        String analysisMode,
        String modelUsed,
        /** 开始生成该报告时服务端时间（UTC，ISO-8601） */
        Instant generationStartedAt,
        /** 构建统计摘要耗时（毫秒） */
        long digestBuildDurationMs,
        /** 调用大模型耗时（毫秒） */
        long llmDurationMs,
        /** 从进入接口逻辑到返回的总耗时（毫秒） */
        long totalDurationMs) {}
