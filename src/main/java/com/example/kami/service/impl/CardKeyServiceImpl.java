package com.example.kami.service.impl;

import cn.hutool.core.util.RandomUtil;
import com.example.kami.dto.BatchGenerateCardRequest;
import com.example.kami.dto.CardKeyBatchResponse;
import com.example.kami.dto.CardKeyResponse;
import com.example.kami.dto.CardQueryRequest;
import com.example.kami.dto.GenerateCardRequest;
import com.example.kami.dto.ProjectCardQueryRequest;
import com.example.kami.entity.CardKey;
import com.example.kami.exception.RateLimitExceededException;
import com.example.kami.repository.CardKeyRepository;
import com.example.kami.service.CardKeyService;
import com.example.kami.service.cache.CardKeyCache;
import com.example.kami.service.cache.CardKeyCacheEntry;
import com.example.kami.service.rate.RateLimiterService;
import org.slf4j.Logger;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class CardKeyServiceImpl implements CardKeyService {

    private static final Logger log = LoggerFactory.getLogger(CardKeyServiceImpl.class);
    private static final int SINGLE_LIMIT_PER_MINUTE = 120;
    private static final int BATCH_LIMIT_PER_MINUTE = 30;

    private final CardKeyRepository repository;
    private final CardKeyCache cache;
    private final RateLimiterService rateLimiterService;

    public CardKeyServiceImpl(CardKeyRepository repository,
                              CardKeyCache cache,
                              RateLimiterService rateLimiterService) {
        this.repository = repository;
        this.cache = cache;
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    @Transactional
    public CardKeyResponse generateCard(GenerateCardRequest request) {
        validateRequest(request);
        rateLimiterService.tryConsume(rateKey("single", request.getProjectId()), SINGLE_LIMIT_PER_MINUTE, Duration.ofMinutes(1));

        String cardValue = generateUniqueCardValue(request);
        CardKey entity = new CardKey(cardValue, request.getProjectId());
        entity = repository.save(entity);
        log.info("Generated card {} for project {}", entity.getCardKey(), entity.getProjectId());

        CardKeyResponse response = toResponse(entity);
        cache.cache(toCacheEntry(response));
        cache.evictProject(entity.getProjectId());
        return response;
    }

    @Override
    @Transactional
    public CardKeyBatchResponse generateCards(BatchGenerateCardRequest request) {
        if (request == null || request.getParameters() == null) {
            throw new IllegalArgumentException("Request parameters must be provided");
        }
        validateRequest(request.getParameters());
        if (request.getCount() <= 0) {
            throw new IllegalArgumentException("Batch size must be greater than zero");
        }
        if (request.getCount() > 500) {
            throw new RateLimitExceededException("Requested batch size exceeds allowable limit");
        }

        String projectId = request.getParameters().getProjectId();
        rateLimiterService.tryConsume(rateKey("batch", projectId), BATCH_LIMIT_PER_MINUTE, Duration.ofMinutes(1));
        cache.evictProject(projectId);

        List<CardKey> entities = new ArrayList<>(request.getCount());
        Set<String> generatedInBatch = new HashSet<>();
        for (int i = 0; i < request.getCount(); i++) {
            String cardValue = generateUniqueCardValue(request.getParameters(), generatedInBatch);
            generatedInBatch.add(cardValue);
            entities.add(new CardKey(cardValue, projectId));
        }

        entities = repository.saveAll(entities);
        log.info("Generated {} cards for project {}", entities.size(), projectId);

        List<CardKeyResponse> responses = entities.stream().map(this::toResponse).toList();
        cache.cacheAll(projectId, responses.stream().map(this::toCacheEntry).toList());
        responses.forEach(item -> cache.cache(toCacheEntry(item)));
        return new CardKeyBatchResponse(responses);
    }

    @Override
    public Optional<CardKeyResponse> findByCard(CardQueryRequest request) {
        if (request == null) {
            return Optional.empty();
        }
        return findByCardKey(request.getCardKey());
    }

    @Override
    public List<CardKeyResponse> findByProject(ProjectCardQueryRequest request) {
        if (request == null) {
            return List.of();
        }
        return findByProjectId(request.getProjectId());
    }

    @Override
    public Optional<CardKeyResponse> findByCardKey(String cardKey) {
        if (!StringUtils.hasText(cardKey)) {
            return Optional.empty();
        }

        Optional<CardKeyCacheEntry> cached = cache.findByCardKey(cardKey);
        if (cached.isPresent()) {
            log.debug("Cache hit for card {}", cardKey);
            return cached.map(this::toResponse);
        }

        return repository.findByCardKey(cardKey)
                .map(entity -> {
                    CardKeyResponse response = toResponse(entity);
                    cache.cache(toCacheEntry(response));
                    return response;
                });
    }

    @Override
    public List<CardKeyResponse> findByProjectId(String projectId) {
        if (!StringUtils.hasText(projectId)) {
            return List.of();
        }

        List<CardKeyCacheEntry> cached = cache.findByProjectId(projectId);
        if (!cached.isEmpty()) {
            log.debug("Cache hit for project {}", projectId);
            return cached.stream().map(this::toResponse).toList();
        }

        List<CardKeyResponse> responses = repository.findByProjectIdOrderByCreatedAtDesc(projectId)
                .stream()
                .map(this::toResponse)
                .toList();
        cache.cacheAll(projectId, responses.stream().map(this::toCacheEntry).toList());
        return responses;
    }

    private void validateRequest(GenerateCardRequest request) {
        if (request.getLength() <= 0) {
            throw new IllegalArgumentException("length must be greater than zero");
        }
        String prefix = request.getPrefix() == null ? "" : request.getPrefix();
        String suffix = request.getSuffix() == null ? "" : request.getSuffix();
        int dynamicLength = request.getLength() - prefix.length() - suffix.length();
        if (dynamicLength < 4) {
            throw new IllegalArgumentException("Requested length is too short for the provided prefix and suffix");
        }
    }

    private String generateUniqueCardValue(GenerateCardRequest request) {
        return generateUniqueCardValue(request, new HashSet<>());
    }

    private String generateUniqueCardValue(GenerateCardRequest request, Set<String> excludes) {
        String prefix = request.getPrefix() == null ? "" : request.getPrefix();
        String suffix = request.getSuffix() == null ? "" : request.getSuffix();
        int dynamicLength = request.getLength() - prefix.length() - suffix.length();
        if (dynamicLength <= 0) {
            dynamicLength = Math.max(4, request.getLength());
        }

        int attempts = 0;
        while (attempts < 20) {
            String body = RandomUtil.randomString(dynamicLength).toUpperCase();
            String candidate = prefix + body + suffix;
            if (!excludes.contains(candidate) && !repository.existsByCardKey(candidate)) {
                return candidate;
            }
            attempts++;
        }
        throw new IllegalStateException("Unable to generate a unique card key after multiple attempts");
    }

    private CardKeyResponse toResponse(CardKey entity) {
        return new CardKeyResponse(entity.getCardKey(), entity.getProjectId(), entity.getCreatedAt());
    }

    private CardKeyResponse toResponse(CardKeyCacheEntry entry) {
        return new CardKeyResponse(entry.getCardKey(), entry.getProjectId(), entry.getCreatedAt());
    }

    private CardKeyCacheEntry toCacheEntry(CardKeyResponse response) {
        return new CardKeyCacheEntry(response.getCardKey(), response.getProjectId(), response.getCreatedAt());
    }

    private String rateKey(String operation, String projectId) {
        return "rate:" + operation + ":" + projectId;
    }
}
