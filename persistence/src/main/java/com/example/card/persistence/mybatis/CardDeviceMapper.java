package com.example.card.persistence.mybatis;

import com.example.card.persistence.domain.CardDevice;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CardDeviceMapper {

    int insert(CardDevice cardDevice);

    CardDevice findById(@Param("id") Long id);

    CardDevice findByCardAndIdentifier(@Param("cardId") Long cardId,
                                       @Param("deviceIdentifier") String deviceIdentifier);

    List<CardDevice> findByCard(@Param("cardId") Long cardId);

    List<CardDevice> findTrustedByCard(@Param("cardId") Long cardId);

    int updateTrust(@Param("id") Long id,
                    @Param("trusted") boolean trusted,
                    @Param("lastVerifiedAt") LocalDateTime lastVerifiedAt);
}
