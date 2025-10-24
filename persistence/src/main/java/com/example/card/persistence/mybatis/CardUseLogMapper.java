package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.CardUseLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CardUseLogMapper {

    int insert(CardUseLog useLog);

    int batchInsert(@Param("logs") List<CardUseLog> logs);

    List<CardUseLog> findRecentByCard(@Param("cardId") Long cardId,
                                      @Param("limit") int limit);

    List<CardUseLog> findRecentByProjectType(@Param("projectTypeId") Long projectTypeId,
                                             @Param("limit") int limit);
}
