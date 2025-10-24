package com.example.kami.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "card_keys", uniqueConstraints = {
        @UniqueConstraint(name = "uk_card_keys_card_key", columnNames = "card_key")
})
public class CardKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "card_key", nullable = false, length = 128, unique = true)
    private String cardKey;

    @Column(name = "project_id", nullable = false, length = 64)
    private String projectId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public CardKey() {
    }

    public CardKey(String cardKey, String projectId) {
        this.cardKey = cardKey;
        this.projectId = projectId;
    }

    @PrePersist
    public void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public String getCardKey() {
        return cardKey;
    }

    public void setCardKey(String cardKey) {
        this.cardKey = cardKey;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
