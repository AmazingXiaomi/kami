package com.example.kami.service;

import com.example.kami.dto.BatchGenerateCardRequest;
import com.example.kami.dto.CardKeyBatchResponse;
import com.example.kami.dto.CardKeyResponse;
import com.example.kami.dto.CardQueryRequest;
import com.example.kami.dto.GenerateCardRequest;
import com.example.kami.dto.ProjectCardQueryRequest;

import java.util.List;
import java.util.Optional;

public interface CardKeyService {

    CardKeyResponse generateCard(GenerateCardRequest request);

    CardKeyBatchResponse generateCards(BatchGenerateCardRequest request);

    Optional<CardKeyResponse> findByCard(CardQueryRequest request);

    Optional<CardKeyResponse> findByCardKey(String cardKey);

    List<CardKeyResponse> findByProject(ProjectCardQueryRequest request);

    List<CardKeyResponse> findByProjectId(String projectId);
}
