package com.mycash.modules.stats.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mycash.error.ApiException;
import com.mycash.modules.stats.dto.CategoryBreakdownResponse;
import com.mycash.modules.stats.dto.CategorySlice;
import com.mycash.modules.stats.dto.StatsOverviewResponse;
import com.mycash.modules.stats.dto.TrendPoint;
import com.mycash.modules.stats.dto.TrendSeriesResponse;
import com.mycash.modules.stats.entity.StatsRawRow;
import com.mycash.modules.stats.mapper.StatsMapper;
import com.mycash.security.UserPrincipal;


@Service
public class StatsService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int DEFAULT_RANGE_DAYS = 90;

    private final StatsMapper statsMapper;

    public StatsService(StatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    public enum Granularity {
        DAY,
        MONTH,
        WEEK,
        YEAR
    }

    @Transactional(readOnly = true)
    public StatsOverviewResponse overview(UserPrincipal principal, Instant from, Instant to) {
        Range r = resolveRange(from, to);
        List<StatsRawRow> rows = statsMapper.selectStatsRaw(principal.id(), r.from(), r.to(), null);
        BigDecimal expense = ZERO;
        BigDecimal income = ZERO;
        long expenseCount = 0;
        long incomeCount = 0;
        for (StatsRawRow row : rows) {
            String d = row.getDirection();
            BigDecimal amt = row.getAmount() != null ? row.getAmount() : ZERO;
            if ("REFUND".equals(row.getFlowType())) {
                expense = expense.subtract(amt);
                expenseCount++;
            } else if ("EXPENSE".equals(d)) {
                expense = expense.add(amt);
                expenseCount++;
            } else if ("INCOME".equals(d)) {
                income = income.add(amt);
                incomeCount++;
            }
        }
        return new StatsOverviewResponse(
                r.from(),
                r.to(),
                expense,
                income,
                expenseCount,
                incomeCount,
                income.subtract(expense));
    }

    @Transactional(readOnly = true)
    public TrendSeriesResponse trend(
            UserPrincipal principal, Instant from, Instant to, String granularity, String direction) {
        Granularity g = parseGranularity(granularity);
        String dir = requireIncomeOrExpense(direction);
        Range r = resolveRange(from, to);
        List<StatsRawRow> rows = statsMapper.selectStatsRaw(principal.id(), r.from(), r.to(), dir);
        Map<String, TrendAgg> buckets = new TreeMap<>();
        for (StatsRawRow row : rows) {
            String period = formatPeriod(LocalDate.ofInstant(row.getTransactionTime(), ZONE), g);
            buckets.computeIfAbsent(period, k -> new TrendAgg()).add(effectiveAmount(row));
        }
        List<TrendPoint> series = new ArrayList<>();
        BigDecimal seriesTotal = ZERO;
        for (Map.Entry<String, TrendAgg> e : buckets.entrySet()) {
            TrendAgg a = e.getValue();
            series.add(new TrendPoint(e.getKey(), a.total, a.count));
            seriesTotal = seriesTotal.add(a.total);
        }
        return new TrendSeriesResponse(g.name(), dir, r.from(), r.to(), seriesTotal, series);
    }

    @Transactional(readOnly = true)
    public CategoryBreakdownResponse byCategory(
            UserPrincipal principal, Instant from, Instant to, String direction) {
        String dir = requireIncomeOrExpense(direction);
        Range r = resolveRange(from, to);
        List<StatsRawRow> rows = statsMapper.selectStatsRaw(principal.id(), r.from(), r.to(), dir);
        Map<Long, CatAgg> map = new LinkedHashMap<>();
        for (StatsRawRow row : rows) {
            Long key = row.getCategoryId() != null ? row.getCategoryId() : -1L;
            String name =
                    row.getCategoryId() != null && row.getCategoryName() != null && !row.getCategoryName().isBlank()
                            ? row.getCategoryName()
                            : "未分类";
            map.computeIfAbsent(key, k -> new CatAgg(name)).add(effectiveAmount(row));
        }
        BigDecimal sum = ZERO;
        for (CatAgg a : map.values()) {
            sum = sum.add(a.total);
        }
        List<CategorySlice> slices = new ArrayList<>();
        for (Map.Entry<Long, CatAgg> e : map.entrySet()) {
            CatAgg a = e.getValue();
            BigDecimal pct =
                    sum.compareTo(ZERO) > 0
                            ? a.total.multiply(BigDecimal.valueOf(100)).divide(sum, 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            long idVal = e.getKey() < 0 ? -1L : e.getKey();
            slices.add(new CategorySlice(idVal < 0 ? null : idVal, a.name, a.total, a.count, pct));
        }
        slices.sort((a, b) -> b.total().compareTo(a.total()));
        return new CategoryBreakdownResponse(dir, r.from(), r.to(), slices);
    }

    private static String requireIncomeOrExpense(String direction) {
        if (direction == null || direction.isBlank()) {
            return "EXPENSE";
        }
        if ("INCOME".equals(direction) || "EXPENSE".equals(direction)) {
            return direction;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DIRECTION", "direction 须为 INCOME 或 EXPENSE");
    }

    private static Granularity parseGranularity(String raw) {
        if (raw == null || raw.isBlank()) {
            return Granularity.MONTH;
        }
        try {
            return Granularity.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_GRANULARITY",
                    "granularity 须为 DAY / WEEK / MONTH / YEAR");
        }
    }

    private static BigDecimal effectiveAmount(StatsRawRow row) {
        BigDecimal amount = row.getAmount() != null ? row.getAmount() : ZERO;
        return "REFUND".equals(row.getFlowType()) ? amount.negate() : amount;
    }

    private static String formatPeriod(LocalDate d, Granularity g) {
        return switch (g) {
            case DAY -> d.toString();
            case MONTH -> java.time.YearMonth.from(d).toString();
            case YEAR -> String.valueOf(d.getYear());
            case WEEK -> {
                WeekFields wf = WeekFields.ISO;
                int y = d.get(wf.weekBasedYear());
                int w = d.get(wf.weekOfWeekBasedYear());
                yield String.format(Locale.ROOT, "%d-W%02d", y, w);
            }
        };
    }

    /** {@code to == null} 表示截至当前时间；{@code from == null} 表示向前默认天数。 */
    private static Range resolveRange(Instant from, Instant to) {
        Instant now = Instant.now();
        Instant t = to != null ? to : now;
        Instant f =
                from != null
                        ? from
                        : t.minus(DEFAULT_RANGE_DAYS, ChronoUnit.DAYS);
        if (f.isAfter(t)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RANGE", "from 不能晚于 to");
        }
        return new Range(f, t);
    }

    private record Range(Instant from, Instant to) {}

    private static final class TrendAgg {
        private BigDecimal total = ZERO;
        private long count;

        void add(BigDecimal amt) {
            BigDecimal a = amt != null ? amt : ZERO;
            total = total.add(a);
            count++;
        }
    }

    private static final class CatAgg {
        private final String name;
        private BigDecimal total = ZERO;
        private long count;

        CatAgg(String name) {
            this.name = name;
        }

        void add(BigDecimal amt) {
            BigDecimal a = amt != null ? amt : ZERO;
            total = total.add(a);
            count++;
        }
    }
}
