package com.mycash.modules.stats.mapper;

import java.time.Instant;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.mycash.modules.stats.entity.StatsRawRow;

@Mapper
public interface StatsMapper {

    List<StatsRawRow> selectStatsRaw(
            @Param("userId") long userId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("direction") String direction);
}
