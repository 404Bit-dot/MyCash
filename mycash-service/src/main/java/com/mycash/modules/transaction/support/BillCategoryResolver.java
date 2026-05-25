package com.mycash.modules.transaction.support;

import java.util.Locale;
import java.util.Map;

/**
 * 将支付宝「交易分类」、微信「交易类型」等导出字段映射到 {@code categories} 表主键（与 schema 种子一致）。
 * 未命中时返回 {@code null}，统计页显示为「未分类」。
 */
public final class BillCategoryResolver {

    /** 与 schema.sql 中 INSERT IGNORE 的 id 一致 */
    private static final long CAT_DINING = 1L;
    private static final long CAT_TRANSPORT = 2L;
    private static final long CAT_SHOPPING = 3L;
    private static final long CAT_HOME = 4L;
    private static final long CAT_UTIL_BILL = 5L;
    private static final long CAT_ENTERTAIN = 6L;
    private static final long CAT_HEALTH = 7L;
    private static final long CAT_EDU = 8L;
    private static final long CAT_FINANCE = 9L;
    private static final long CAT_INSURANCE = 10L;
    private static final long CAT_CHARITY = 11L;
    private static final long CAT_OTHER = 12L;

    private static final Map<String, Long> ALIPAY_EXACT =
            Map.ofEntries(
                    Map.entry("餐饮美食", CAT_DINING),
                    Map.entry("交通出行", CAT_TRANSPORT),
                    Map.entry("日用百货", CAT_SHOPPING),
                    Map.entry("服饰装扮", CAT_SHOPPING),
                    Map.entry("数码电器", CAT_SHOPPING),
                    Map.entry("美妆洗护", CAT_SHOPPING),
                    Map.entry("母婴亲子", CAT_SHOPPING),
                    Map.entry("家居家装", CAT_HOME),
                    Map.entry("生活服务", CAT_HOME),
                    Map.entry("宠物", CAT_HOME),
                    Map.entry("住房物业", CAT_HOME),
                    Map.entry("充值缴费", CAT_UTIL_BILL),
                    Map.entry("公用事业", CAT_UTIL_BILL),
                    Map.entry("文化休闲", CAT_ENTERTAIN),
                    Map.entry("休闲娱乐", CAT_ENTERTAIN),
                    Map.entry("运动户外", CAT_ENTERTAIN),
                    Map.entry("酒店旅游", CAT_ENTERTAIN),
                    Map.entry("美容美发", CAT_ENTERTAIN),
                    Map.entry("医疗健康", CAT_HEALTH),
                    Map.entry("教育培训", CAT_EDU),
                    Map.entry("投资理财", CAT_FINANCE),
                    Map.entry("保险", CAT_INSURANCE),
                    Map.entry("互助保障", CAT_INSURANCE),
                    Map.entry("公益捐赠", CAT_CHARITY),
                    Map.entry("乡村助农", CAT_CHARITY),
                    Map.entry("转账红包", CAT_OTHER),
                    Map.entry("信用借还", CAT_OTHER),
                    Map.entry("商家服务", CAT_OTHER),
                    Map.entry("爱车养车", CAT_TRANSPORT),
                    Map.entry("其他", CAT_OTHER));

    private BillCategoryResolver() {}

    /** 支付宝 CSV「交易分类」列原值 */
    public static Long resolveAlipayTradingCategory(String label) {
        if (label == null) {
            return null;
        }
        String n = label.trim();
        if (n.isEmpty()) {
            return null;
        }
        Long exact = ALIPAY_EXACT.get(n);
        if (exact != null) {
            return exact;
        }
        String lower = n.toLowerCase(Locale.ROOT);
        if (lower.contains("餐饮") || n.contains("正餐") || n.contains("外卖") || n.contains("零食")) {
            return CAT_DINING;
        }
        if (lower.contains("交通") || n.contains("打车") || n.contains("停车") || n.contains("加油")) {
            return CAT_TRANSPORT;
        }
        if (n.contains("百货") || n.contains("购物") || n.contains("服饰") || n.contains("数码")) {
            return CAT_SHOPPING;
        }
        if (n.contains("家居") || n.contains("物业") || n.contains("生活缴费") || n.contains("家务")) {
            return CAT_HOME;
        }
        if (n.contains("充值") || n.contains("缴费") || n.contains("话费") || n.contains("宽带")) {
            return CAT_UTIL_BILL;
        }
        if (n.contains("休闲") || n.contains("娱乐") || n.contains("旅游") || n.contains("酒店")) {
            return CAT_ENTERTAIN;
        }
        if (n.contains("医疗") || n.contains("医院") || n.contains("药品")) {
            return CAT_HEALTH;
        }
        if (n.contains("教育") || n.contains("培训") || n.contains("学费")) {
            return CAT_EDU;
        }
        if (n.contains("理财") || n.contains("基金") || n.contains("股票")) {
            return CAT_FINANCE;
        }
        if (n.contains("公益") || n.contains("捐赠")) {
            return CAT_CHARITY;
        }
        if (n.contains("保险")) {
            return CAT_INSURANCE;
        }
        if (n.contains("转账") || n.contains("红包") || n.contains("借还") || n.contains("还款")) {
            return CAT_OTHER;
        }
        return null;
    }

    /** 微信「交易类型」列（商户消费、转账、微信红包等） */
    public static Long resolveWechatTradeType(String type) {
        if (type == null) {
            return null;
        }
        String n = type.trim();
        if (n.isEmpty()) {
            return null;
        }
        if (n.contains("商户消费") || n.contains("付款码") || n.contains("二维码收款")) {
            return CAT_SHOPPING;
        }
        if (n.contains("转账")) {
            return CAT_OTHER;
        }
        if (n.contains("红包")) {
            return CAT_ENTERTAIN;
        }
        if (n.contains("群收款") || n.contains("AA收款")) {
            return CAT_OTHER;
        }
        if (n.contains("充值") || n.contains("手机充值")) {
            return CAT_UTIL_BILL;
        }
        if (n.contains("信用卡还款") || n.contains("还款")) {
            return CAT_UTIL_BILL;
        }
        if (n.contains("退款")) {
            return null;
        }
        if (n.contains("打车") || n.contains("铁路") || n.contains("机票")) {
            return CAT_TRANSPORT;
        }
        if (n.contains("餐饮") || n.contains("外卖")) {
            return CAT_DINING;
        }
        return CAT_OTHER;
    }
}
