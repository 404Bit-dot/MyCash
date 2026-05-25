package com.mycash.modules.ai.controller;

import java.time.YearMonth;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mycash.error.ApiException;
import com.mycash.modules.ai.AiAnalysisMode;
import com.mycash.modules.ai.dto.AiChatRequest;
import com.mycash.modules.ai.dto.AiChatResponse;
import com.mycash.modules.ai.dto.MonthlyAiReportResponse;
import com.mycash.modules.ai.service.AiInsightService;
import com.mycash.security.UserPrincipal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/ai")
@Validated
@Tag(name = "AI 分析", description = "基于账单统计的大模型简报与问答（需配置 OPENAI_API_KEY）")
@SecurityRequirement(name = "bearerAuth")
public class AiController {

    private final AiInsightService aiInsightService;

    public AiController(AiInsightService aiInsightService) {
        this.aiInsightService = aiInsightService;
    }

    @GetMapping("/monthly-report")
    @Operation(summary = "生成指定自然月的 AI 消费简报；mode=DEEP|FAST（默认 FAST，快速用 Flash 模型）")
    public MonthlyAiReportResponse monthlyReport(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("month") String month,
            @RequestParam(value = "mode", required = false) String mode) {
        YearMonth ym = parseYearMonth(month);
        AiAnalysisMode m =
                AiAnalysisMode.parseParam(mode, AiAnalysisMode.FAST);
        return aiInsightService.monthlyReport(principal, ym, m);
    }

    @PostMapping("/chat")
    @Operation(summary = "财务相关问答；可选 contextMonth；mode=DEEP|FAST（默认 FAST）")
    public AiChatResponse chat(
            @AuthenticationPrincipal UserPrincipal principal, @RequestBody @Valid AiChatRequest body) {
        return aiInsightService.chat(principal, body);
    }

    private static YearMonth parseYearMonth(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_MONTH", "month 必填，格式 yyyy-MM");
        }
        try {
            return YearMonth.parse(raw.trim());
        } catch (Exception e) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "INVALID_MONTH", "month 须为 yyyy-MM，例如 2026-04");
        }
    }
}
