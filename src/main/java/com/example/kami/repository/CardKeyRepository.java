package com.example.kami.repository;

import com.example.kami.entity.CardKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CardKeyRepository extends JpaRepository<CardKey, Long> {

    Optional<CardKey> findByCardKey(String cardKey);

    List<CardKey> findByProjectIdOrderByCreatedAtDesc(String projectId);

    boolean existsByCardKey(String cardKey);
}
