package com.example.card.common.exception;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ErrorCode {
    SUCCESS("SUCCESS", "Success"),
    BUSINESS_ERROR("BUSINESS_ERROR", "Business rule violation"),
    VALIDATION_ERROR("VALIDATION_ERROR", "Validation failed"),
    BAD_REQUEST("BAD_REQUEST", "Bad request"),
    INTERNAL_ERROR("INTERNAL_ERROR", "Internal server error");

    private final String code;
    private final String defaultMessage;
}
