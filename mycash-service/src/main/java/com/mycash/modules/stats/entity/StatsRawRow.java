package com.mycash.modules.stats.entity;

import java.math.BigDecimal;
import java.time.Instant;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class StatsRawRow {

    private Instant transactionTime;
    private BigDecimal amount;
    private Long categoryId;
    private String direction;
    private String flowType;
    private String categoryName;
}
