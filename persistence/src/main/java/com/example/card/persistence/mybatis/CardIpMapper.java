package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.CardIp;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CardIpMapper {

    int insert(CardIp cardIp);

    CardIp findById(@Param("id") Long id);

    CardIp findByCardAndAddress(@Param("cardId") Long cardId, @Param("ipAddress") String ipAddress);

    List<CardIp> findByCard(@Param("cardId") Long cardId);

    List<CardIp> findTrustedByCard(@Param("cardId") Long cardId);

    int updateLastSeen(@Param("id") Long id,
                       @Param("trusted") boolean trusted,
                       @Param("lastSeenAt") LocalDateTime lastSeenAt);
}
