package com.mycash.modules.stats.dto;

import java.math.BigDecimal;

public record TrendPoint(String period, BigDecimal total, long count) {}
