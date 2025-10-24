package com.example.kami.service;

import com.example.kami.dto.BatchGenerateCardRequest;
import com.example.kami.dto.CardKeyBatchResponse;
import com.example.kami.dto.CardKeyResponse;
import com.example.kami.dto.GenerateCardRequest;
import com.example.kami.repository.CardKeyRepository;
import com.example.kami.service.cache.CardKeyCache;
import com.example.kami.support.CardKeyCacheTestConfig;
import com.example.kami.support.InMemoryCardKeyCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(CardKeyCacheTestConfig.class)
class CardKeyServiceTest {

    @Autowired
    private CardKeyService cardKeyService;

    @Autowired
    private CardKeyRepository cardKeyRepository;

    @Autowired
    private CardKeyCache cardKeyCache;

    @AfterEach
    void cleanup() {
        cardKeyRepository.deleteAll();
    }

    @Test
    void generateCardShouldRespectLengthAndAffixes() {
        GenerateCardRequest request = new GenerateCardRequest();
        request.setProjectId("project-alpha");
        request.setLength(24);
        request.setPrefix("PRE");
        request.setSuffix("SUF");

        CardKeyResponse response = cardKeyService.generateCard(request);

        assertThat(response.getCardKey()).startsWith("PRE");
        assertThat(response.getCardKey()).endsWith("SUF");
        assertThat(response.getCardKey()).hasSize(24);
        assertThat(response.getProjectId()).isEqualTo("project-alpha");
        assertThat(cardKeyRepository.findByCardKey(response.getCardKey())).isPresent();
    }

    @Test
    void generateCardsShouldCreateBatchAndCacheProject() {
        GenerateCardRequest parameters = new GenerateCardRequest();
        parameters.setProjectId("project-beta");
        parameters.setLength(20);
        BatchGenerateCardRequest request = new BatchGenerateCardRequest();
        request.setParameters(parameters);
        request.setCount(5);

        CardKeyBatchResponse batchResponse = cardKeyService.generateCards(request);
        assertThat(batchResponse.getCards()).hasSize(5);
        assertThat(batchResponse.getCards()).extracting(CardKeyResponse::getCardKey).doesNotHaveDuplicates();

        List<CardKeyResponse> initial = cardKeyService.findByProjectId("project-beta");
        assertThat(initial).hasSize(5);

        cardKeyRepository.deleteAll();

        List<CardKeyResponse> cached = cardKeyService.findByProjectId("project-beta");
        assertThat(cached).hasSize(5);
        assertThat(cached).containsExactlyInAnyOrderElementsOf(initial);
    }

    @Test
    void findByCardKeyShouldLeverageCache() {
        GenerateCardRequest request = new GenerateCardRequest();
        request.setProjectId("project-gamma");
        request.setLength(18);

        CardKeyResponse generated = cardKeyService.generateCard(request);
        Optional<CardKeyResponse> found = cardKeyService.findByCardKey(generated.getCardKey());

        assertThat(found).isPresent();
        assertThat(found.get().getCardKey()).isEqualTo(generated.getCardKey());

        assertThat(cardKeyCache).isInstanceOf(InMemoryCardKeyCache.class);
        InMemoryCardKeyCache inMemoryCache = (InMemoryCardKeyCache) cardKeyCache;
        assertThat(inMemoryCache.getSingleHits()).isGreaterThanOrEqualTo(1);
    }
}
