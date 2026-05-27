package com.mycash.modules.transaction.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.mycash.modules.transaction.entity.Transaction;

@Mapper
public interface TransactionMapper {

    int insert(Transaction row);

    int update(Transaction row);

    int deleteByIdAndUserId(@Param("id") long id, @Param("userId") long userId);

    Transaction selectByIdAndUserId(@Param("id") long id, @Param("userId") long userId);

    Transaction selectExpenseByOrderNo(@Param("userId") long userId, @Param("orderNo") String orderNo);

    int countByUserIdAndTransactionNo(@Param("userId") long userId, @Param("transactionNo") String transactionNo);

    List<Transaction> selectPage(
            @Param("userId") long userId,
            @Param("source") String source,
            @Param("direction") String direction,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("keyword") String keyword,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int countPage(
            @Param("userId") long userId,
            @Param("source") String source,
            @Param("direction") String direction,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("keyword") String keyword);

    /** 指定期内支出金额最高的若干笔（用于 AI 简报上下文） */
    List<Transaction> selectTopExpenseByAmount(
            @Param("userId") long userId,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("limit") int limit);

    /** 按统计归属日查询流水（与日历/趋势口径一致） */
    List<Transaction> selectStatsDayPage(
            @Param("userId") long userId,
            @Param("direction") String direction,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("offset") int offset,
            @Param("limit") int limit);

    int countStatsDayPage(
            @Param("userId") long userId,
            @Param("direction") String direction,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to);
}
