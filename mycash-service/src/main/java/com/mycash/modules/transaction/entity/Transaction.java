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
    /** 流水唯一号。为兼容旧 API，仍映射到 transaction_no。 */
    private String transactionNo;
    /** 订单号，同一订单可对应支付、退款等多条流水。 */
    private String orderNo;
    /** 退款等冲正流水关联的原订单号。 */
    private String relatedOrderNo;
    private Instant transactionTime;
    /** 统计归属时间。退款可回冲到原订单发生时间。 */
    private Instant accountingTime;
    private Long categoryId;
    private String counterparty;
    private String description;
    private BigDecimal amount;
    /** INCOME / EXPENSE / NEUTRAL */
    private String direction;
    /** PAYMENT / REFUND / TRANSFER / NEUTRAL / OTHER */
    private String flowType;
    private String status;
    private String rawData;
    private Instant createdAt;
}
