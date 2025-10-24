package com.example.kami.support;

import com.example.kami.service.cache.CardKeyCache;
import com.example.kami.service.cache.CardKeyCacheEntry;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class InMemoryCardKeyCache implements CardKeyCache {

    private final Map<String, CardKeyCacheEntry> entries = new ConcurrentHashMap<>();
    private final Map<String, List<CardKeyCacheEntry>> projectEntries = new ConcurrentHashMap<>();
    private final AtomicInteger singleHits = new AtomicInteger();

    @Override
    public Optional<CardKeyCacheEntry> findByCardKey(String cardKey) {
        CardKeyCacheEntry entry = entries.get(cardKey);
        if (entry != null) {
            singleHits.incrementAndGet();
        }
        return Optional.ofNullable(entry);
    }

    @Override
    public void cache(CardKeyCacheEntry entry) {
        if (entry != null) {
            entries.put(entry.getCardKey(), cloneEntry(entry));
        }
    }

    @Override
    public void cacheAll(String projectId, List<CardKeyCacheEntry> entries) {
        if (projectId == null) {
            return;
        }
        projectEntries.put(projectId, entries.stream().map(this::cloneEntry).toList());
    }

    @Override
    public List<CardKeyCacheEntry> findByProjectId(String projectId) {
        List<CardKeyCacheEntry> cached = projectEntries.get(projectId);
        if (cached == null) {
            return Collections.emptyList();
        }
        return cached.stream().map(this::cloneEntry).toList();
    }

    @Override
    public void evict(String cardKey) {
        entries.remove(cardKey);
    }

    @Override
    public void evictProject(String projectId) {
        projectEntries.remove(projectId);
    }

    public int getSingleHits() {
        return singleHits.get();
    }

    private CardKeyCacheEntry cloneEntry(CardKeyCacheEntry entry) {
        return new CardKeyCacheEntry(entry.getCardKey(), entry.getProjectId(),
                entry.getCreatedAt() != null ? entry.getCreatedAt() : Instant.now());
    }
}
