package com.example.kami.controller;

import com.example.kami.dto.ApiResponse;
import com.example.kami.dto.BatchGenerateCardRequest;
import com.example.kami.dto.CardKeyBatchResponse;
import com.example.kami.dto.CardKeyResponse;
import com.example.kami.dto.CardQueryRequest;
import com.example.kami.dto.GenerateCardRequest;
import com.example.kami.dto.ProjectCardQueryRequest;
import com.example.kami.service.CardKeyService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api")
@Validated
public class CardKeyController {

    private static final Logger log = LoggerFactory.getLogger(CardKeyController.class);

    private final CardKeyService cardKeyService;

    public CardKeyController(CardKeyService cardKeyService) {
        this.cardKeyService = cardKeyService;
    }

    @PostMapping("/cards")
    public ResponseEntity<ApiResponse<CardKeyResponse>> generateCard(@Valid @RequestBody GenerateCardRequest request) {
        log.info("Received request to generate card for project {}", request.getProjectId());
        CardKeyResponse response = cardKeyService.generateCard(request);
        return ResponseEntity.ok(ApiResponse.success("Card generated", response));
    }

    @PostMapping("/cards/batch")
    public ResponseEntity<ApiResponse<CardKeyBatchResponse>> generateCards(@Valid @RequestBody BatchGenerateCardRequest request) {
        log.info("Received request to generate {} cards for project {}", request.getCount(),
                request.getParameters() != null ? request.getParameters().getProjectId() : "unknown");
        CardKeyBatchResponse response = cardKeyService.generateCards(request);
        return ResponseEntity.ok(ApiResponse.success("Cards generated", response));
    }

    @GetMapping("/cards/{cardKey}")
    public ResponseEntity<ApiResponse<CardKeyResponse>> findByCard(@PathVariable("cardKey") String cardKey) {
        log.debug("Looking up card {}", cardKey);
        CardQueryRequest request = new CardQueryRequest();
        request.setCardKey(cardKey);
        Optional<CardKeyResponse> response = cardKeyService.findByCard(request);
        return response
                .map(card -> ResponseEntity.ok(ApiResponse.success(card)))
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.failure("Card not found")));
    }

    @GetMapping("/projects/{projectId}/cards")
    public ResponseEntity<ApiResponse<List<CardKeyResponse>>> listByProject(@PathVariable("projectId") String projectId) {
        log.debug("Listing cards for project {}", projectId);
        ProjectCardQueryRequest request = new ProjectCardQueryRequest();
        request.setProjectId(projectId);
        List<CardKeyResponse> cards = cardKeyService.findByProject(request);
        return ResponseEntity.ok(ApiResponse.success(cards));
    }
}
