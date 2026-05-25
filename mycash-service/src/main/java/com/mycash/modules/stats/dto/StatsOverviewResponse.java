package com.mycash.modules.stats.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record StatsOverviewResponse(
        Instant from,
        Instant to,
        BigDecimal totalExpense,
        BigDecimal totalIncome,
        long expenseCount,
        long incomeCount,
        BigDecimal net) {}
