package com.example.kami.service.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Component
public class RedisCardKeyCache implements CardKeyCache {

    private static final Logger log = LoggerFactory.getLogger(RedisCardKeyCache.class);
    private static final Duration TTL = Duration.ofMinutes(30);
    private static final String CARD_KEY_PREFIX = "card:key:";
    private static final String PROJECT_KEY_PREFIX = "card:project:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final TypeReference<List<CardKeyCacheEntry>> listTypeReference = new TypeReference<>() {
    };

    public RedisCardKeyCache(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
    }

    @Override
    public Optional<CardKeyCacheEntry> findByCardKey(String cardKey) {
        try {
            String payload = redisTemplate.opsForValue().get(cardKeyKey(cardKey));
            if (payload == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(payload, CardKeyCacheEntry.class));
        } catch (JsonProcessingException | DataAccessException ex) {
            log.debug("Failed to read card key cache entry for {}", cardKey, ex);
            return Optional.empty();
        }
    }

    @Override
    public void cache(CardKeyCacheEntry entry) {
        if (entry == null || entry.getCardKey() == null) {
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(entry);
            redisTemplate.opsForValue().set(cardKeyKey(entry.getCardKey()), payload, TTL);
        } catch (JsonProcessingException | DataAccessException ex) {
            log.debug("Failed to cache card key entry {}", entry.getCardKey(), ex);
        }
    }

    @Override
    public void cacheAll(String projectId, List<CardKeyCacheEntry> entries) {
        if (projectId == null) {
            return;
        }
        try {
            String payload = objectMapper.writeValueAsString(entries);
            redisTemplate.opsForValue().set(projectKey(projectId), payload, TTL);
        } catch (JsonProcessingException | DataAccessException ex) {
            log.debug("Failed to cache project {} entries", projectId, ex);
        }
    }

    @Override
    public List<CardKeyCacheEntry> findByProjectId(String projectId) {
        try {
            String payload = redisTemplate.opsForValue().get(projectKey(projectId));
            if (payload == null) {
                return Collections.emptyList();
            }
            List<CardKeyCacheEntry> entries = objectMapper.readValue(payload, listTypeReference);
            entries.removeIf(Objects::isNull);
            return entries;
        } catch (JsonProcessingException | DataAccessException ex) {
            log.debug("Failed to read project cache for {}", projectId, ex);
            return Collections.emptyList();
        }
    }

    @Override
    public void evict(String cardKey) {
        try {
            redisTemplate.delete(cardKeyKey(cardKey));
        } catch (DataAccessException ex) {
            log.debug("Failed to evict card key {}", cardKey, ex);
        }
    }

    @Override
    public void evictProject(String projectId) {
        try {
            redisTemplate.delete(projectKey(projectId));
        } catch (DataAccessException ex) {
            log.debug("Failed to evict project cache {}", projectId, ex);
        }
    }

    private String cardKeyKey(String value) {
        return CARD_KEY_PREFIX + value;
    }

    private String projectKey(String value) {
        return PROJECT_KEY_PREFIX + value;
    }
}
