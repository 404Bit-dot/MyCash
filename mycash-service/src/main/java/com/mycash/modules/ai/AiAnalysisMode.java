package com.mycash.modules.ai;

import java.util.Locale;

import org.springframework.http.HttpStatus;

import com.mycash.error.ApiException;

public enum AiAnalysisMode {
    DEEP,
    FAST;

    /** {@code raw} 为空则返回 {@code defaultMode}。 */
    public static AiAnalysisMode parseParam(String raw, AiAnalysisMode defaultMode) {
        if (raw == null || raw.isBlank()) {
            return defaultMode;
        }
        String u = raw.trim().toUpperCase(Locale.ROOT);
        if ("DEEP".equals(u)) {
            return DEEP;
        }
        if ("FAST".equals(u)) {
            return FAST;
        }
        throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_ANALYSIS_MODE",
                "mode 须为 DEEP（深度）或 FAST（快速），可省略使用接口默认值");
    }
}
