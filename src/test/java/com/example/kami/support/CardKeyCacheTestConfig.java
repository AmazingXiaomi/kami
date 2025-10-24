package com.example.kami.support;

import com.example.kami.service.cache.CardKeyCache;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class CardKeyCacheTestConfig {

    @Bean
    @Primary
    public CardKeyCache cardKeyCache() {
        return new InMemoryCardKeyCache();
    }
}
