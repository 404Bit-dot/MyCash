package com.mycash.modules.stats.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TrendSeriesResponse(
        String granularity,
        String direction,
        Instant from,
        Instant to,
        BigDecimal seriesTotal,
        List<TrendPoint> series) {}
