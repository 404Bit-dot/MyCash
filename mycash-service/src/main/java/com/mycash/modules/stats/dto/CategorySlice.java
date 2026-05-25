package com.mycash.modules.stats.dto;

import java.math.BigDecimal;

public record CategorySlice(Long categoryId, String name, BigDecimal total, long count, BigDecimal percent) {}
