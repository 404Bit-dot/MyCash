package com.mycash.modules.transaction.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mycash.error.ApiException;
import com.mycash.modules.transaction.dto.CreateTransactionRequest;
import com.mycash.modules.transaction.dto.TransactionPageResponse;
import com.mycash.modules.transaction.dto.TransactionResponse;
import com.mycash.modules.transaction.dto.UpdateTransactionRequest;
import com.mycash.modules.transaction.entity.Transaction;
import com.mycash.modules.transaction.mapper.TransactionMapper;
import com.mycash.security.UserPrincipal;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private static final ZoneId STATS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int MAX_PAGE_SIZE = 100;

    private final TransactionMapper transactionMapper;

    @Transactional(readOnly = true)
    public TransactionPageResponse list(
            UserPrincipal principal,
            int page,
            int size,
            String source,
            String direction,
            Instant from,
            Instant to,
            String keyword) {
        int p = Math.max(0, page);
        int s = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        long userId = principal.id();
        int offset = p * s;
        String src = blankToNull(source);
        String dir = blankToNull(direction);
        String kw = blankToNull(keyword);
        int total = transactionMapper.countPage(userId, src, dir, from, to, kw);
        List<Transaction> rows = transactionMapper.selectPage(userId, src, dir, from, to, kw, offset, s);
        List<TransactionResponse> content = rows.stream().map(TransactionService::toResponse).toList();
        return new TransactionPageResponse(content, total, p, s);
    }

    @Transactional(readOnly = true)
    public TransactionPageResponse listStatsDay(
            UserPrincipal principal, LocalDate date, String direction, int page, int size) {
        if (date == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE", "date 不能为空");
        }
        String dir = requireIncomeOrExpense(direction);
        int p = Math.max(0, page);
        int s = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        long userId = principal.id();
        Instant from = date.atStartOfDay(STATS_ZONE).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(STATS_ZONE).minusNanos(1).toInstant();
        int offset = p * s;
        int total = transactionMapper.countStatsDayPage(userId, dir, from, to);
        List<Transaction> rows = transactionMapper.selectStatsDayPage(userId, dir, from, to, offset, s);
        List<TransactionResponse> content = rows.stream().map(TransactionService::toResponse).toList();
        return new TransactionPageResponse(content, total, p, s);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getById(UserPrincipal principal, long id) {
        Transaction row = transactionMapper.selectByIdAndUserId(id, principal.id());
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TX_NOT_FOUND", "记录不存在");
        }
        return toResponse(row);
    }

    @Transactional
    public TransactionResponse create(UserPrincipal principal, CreateTransactionRequest body) {
        Instant now = Instant.now();
        String no = "MANUAL-" + UUID.randomUUID().toString().replace("-", "");
        Transaction t = new Transaction();
        t.setUserId(principal.id());
        t.setSource("MANUAL");
        t.setTransactionNo(no);
        t.setOrderNo(no);
        t.setTransactionTime(body.transactionTime());
        t.setAccountingTime(body.transactionTime());
        t.setCounterparty(body.counterparty());
        t.setDescription(body.description());
        t.setAmount(body.amount());
        t.setDirection(body.direction());
        t.setFlowType("NEUTRAL".equals(body.direction()) ? "NEUTRAL" : "PAYMENT");
        t.setStatus(body.status());
        t.setCreatedAt(now);
        transactionMapper.insert(t);
        return toResponse(transactionMapper.selectByIdAndUserId(t.getId(), principal.id()));
    }

    @Transactional
    public TransactionResponse update(UserPrincipal principal, long id, UpdateTransactionRequest body) {
        Transaction existing = transactionMapper.selectByIdAndUserId(id, principal.id());
        if (existing == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TX_NOT_FOUND", "记录不存在");
        }
        if (body.direction() != null) {
            String d = body.direction();
            if (!d.equals("INCOME") && !d.equals("EXPENSE") && !d.equals("NEUTRAL")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DIRECTION", "direction 无效");
            }
            existing.setDirection(d);
            if (!"REFUND".equals(existing.getFlowType())) {
                existing.setFlowType("NEUTRAL".equals(d) ? "NEUTRAL" : "PAYMENT");
            }
        }
        if (body.transactionTime() != null) {
            existing.setTransactionTime(body.transactionTime());
            if (!"REFUND".equals(existing.getFlowType())) {
                existing.setAccountingTime(body.transactionTime());
            }
        }
        if (body.counterparty() != null) {
            existing.setCounterparty(body.counterparty());
        }
        if (body.description() != null) {
            existing.setDescription(body.description());
        }
        if (body.amount() != null) {
            existing.setAmount(body.amount());
        }
        if (body.status() != null) {
            existing.setStatus(body.status());
        }
        if (Boolean.TRUE.equals(body.clearCategory())) {
            existing.setCategoryId(null);
        } else if (body.categoryId() != null) {
            existing.setCategoryId(body.categoryId());
        }
        transactionMapper.update(existing);
        return toResponse(transactionMapper.selectByIdAndUserId(id, principal.id()));
    }

    @Transactional
    public void delete(UserPrincipal principal, long id) {
        int n = transactionMapper.deleteByIdAndUserId(id, principal.id());
        if (n == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "TX_NOT_FOUND", "记录不存在");
        }
    }

    private static String requireIncomeOrExpense(String direction) {
        if (direction == null || direction.isBlank()) {
            return "EXPENSE";
        }
        String d = direction.trim().toUpperCase(Locale.ROOT);
        if ("INCOME".equals(d) || "EXPENSE".equals(d)) {
            return d;
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DIRECTION", "direction 须为 INCOME 或 EXPENSE");
    }

    private static String blankToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static TransactionResponse toResponse(Transaction e) {
        return new TransactionResponse(
                e.getId(),
                e.getSource(),
                e.getTransactionNo(),
                e.getOrderNo(),
                e.getRelatedOrderNo(),
                e.getTransactionTime(),
                e.getAccountingTime(),
                e.getCategoryId(),
                e.getCounterparty(),
                e.getDescription(),
                e.getAmount(),
                e.getDirection(),
                e.getFlowType(),
                e.getStatus(),
                e.getCreatedAt());
    }
}
