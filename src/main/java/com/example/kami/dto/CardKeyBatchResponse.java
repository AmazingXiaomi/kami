package com.example.kami.dto;

import java.util.List;

public class CardKeyBatchResponse {

    private List<CardKeyResponse> cards;

    public CardKeyBatchResponse() {
    }

    public CardKeyBatchResponse(List<CardKeyResponse> cards) {
        this.cards = cards;
    }

    public List<CardKeyResponse> getCards() {
        return cards;
    }

    public void setCards(List<CardKeyResponse> cards) {
        this.cards = cards;
    }
}
