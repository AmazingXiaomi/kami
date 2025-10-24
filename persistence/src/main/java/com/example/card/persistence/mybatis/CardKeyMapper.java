package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.CardKey;
import com.example.card.persistence.domain.value.CardStatusDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CardKeyMapper {

    int insert(CardKey cardKey);

    int batchInsert(@Param("cardKeys") List<CardKey> cardKeys);

    int updateStatus(@Param("id") Long id, @Param("statusDetail") CardStatusDetail statusDetail);

    int markRevoked(@Param("id") Long id, @Param("revokedAt") LocalDateTime revokedAt);

    CardKey findById(@Param("id") Long id);

    CardKey findByCardToken(@Param("cardToken") String cardToken);

    List<CardKey> findActiveByProjectType(@Param("projectTypeId") Long projectTypeId,
                                          @Param("limit") int limit);
}
