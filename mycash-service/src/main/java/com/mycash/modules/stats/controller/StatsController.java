package com.mycash.modules.stats.controller;

import java.time.Instant;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.mycash.modules.stats.dto.CategoryBreakdownResponse;
import com.mycash.modules.stats.dto.StatsOverviewResponse;
import com.mycash.modules.stats.dto.TrendSeriesResponse;
import com.mycash.modules.stats.service.StatsService;
import com.mycash.modules.transaction.dto.TransactionPageResponse;
import com.mycash.modules.transaction.service.TransactionService;
import com.mycash.security.UserPrincipal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/stats")
@Validated
@Tag(name = "统计分析", description = "消费汇总、趋势、分类占比（Phase 2）")
@SecurityRequirement(name = "bearerAuth")
public class StatsController {

    private final StatsService statsService;
    private final TransactionService transactionService;

    public StatsController(StatsService statsService, TransactionService transactionService) {
        this.statsService = statsService;
        this.transactionService = transactionService;
    }

    @GetMapping("/overview")
    @Operation(summary = "时间范围内收入/支出汇总与笔数")
    public StatsOverviewResponse overview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return statsService.overview(principal, from, to);
    }

    @GetMapping("/trend")
    @Operation(summary = "按日/周/月/年聚合的趋势序列（收入或支出）")
    public TrendSeriesResponse trend(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false, defaultValue = "MONTH") String granularity,
            @RequestParam(required = false, defaultValue = "EXPENSE") String direction) {
        return statsService.trend(principal, from, to, granularity, direction);
    }

    @GetMapping("/by-category")
    @Operation(summary = "分类占比（需为流水指定 categoryId；未指定归为「未分类」）")
    public CategoryBreakdownResponse byCategory(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false, defaultValue = "EXPENSE") String direction) {
        return statsService.byCategory(principal, from, to, direction);
    }

    @GetMapping("/day-transactions")
    @Operation(summary = "某日统计口径下的流水明细（按 accounting_time，与月度日历一致）")
    public TransactionPageResponse dayTransactions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false, defaultValue = "EXPENSE") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return transactionService.listStatsDay(principal, date, direction, page, size);
    }
}
