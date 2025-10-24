package com.example.card.persistence.domain;

import com.example.card.persistence.domain.enums.UsageOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "card_use_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(exclude = {"card", "projectType", "cardDevice"})
public class CardUseLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "card_id", nullable = false)
    private Long cardId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id", insertable = false, updatable = false)
    private CardKey card;

    @Column(name = "project_type_id", nullable = false)
    private Long projectTypeId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_type_id", insertable = false, updatable = false)
    private ProjectType projectType;

    @Column(name = "card_device_id")
    private Long cardDeviceId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_device_id", insertable = false, updatable = false)
    private CardDevice cardDevice;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 32)
    private UsageOutcome outcome;

    @Column(name = "result_code", length = 64)
    private String resultCode;

    @Column(name = "result_message", length = 255)
    private String resultMessage;

    @Column(name = "amount", precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "currency", length = 3)
    private String currency;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
