package com.mycash.modules.stats.dto;

import java.time.Instant;
import java.util.List;

public record CategoryBreakdownResponse(String direction, Instant from, Instant to, List<CategorySlice> slices) {}
