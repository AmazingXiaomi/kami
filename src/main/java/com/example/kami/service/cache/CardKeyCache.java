package com.example.kami.service.cache;

import java.util.List;
import java.util.Optional;

public interface CardKeyCache {

    Optional<CardKeyCacheEntry> findByCardKey(String cardKey);

    void cache(CardKeyCacheEntry entry);

    void cacheAll(String projectId, List<CardKeyCacheEntry> entries);

    List<CardKeyCacheEntry> findByProjectId(String projectId);

    void evict(String cardKey);

    void evictProject(String projectId);
}
