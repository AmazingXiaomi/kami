package com.example.kami.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CardQueryRequest {

    @NotBlank(message = "cardKey must not be blank")
    @Size(max = 128, message = "cardKey must not exceed 128 characters")
    private String cardKey;

    public String getCardKey() {
        return cardKey;
    }

    public void setCardKey(String cardKey) {
        this.cardKey = cardKey;
    }
}
