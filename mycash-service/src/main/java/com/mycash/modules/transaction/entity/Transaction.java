package com.mycash.modules.transaction.entity;

import java.math.BigDecimal;
import java.time.Instant;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class Transaction {

    private Long id;
    private Long userId;
    /** ALIPAY / WECHAT / MANUAL */
    private String source;
    private String transactionNo;
    private Instant transactionTime;
    private Long categoryId;
    private String counterparty;
    private String description;
    private BigDecimal amount;
    /** INCOME / EXPENSE / NEUTRAL */
    private String direction;
    private String status;
    private String rawData;
    private Instant createdAt;
}
