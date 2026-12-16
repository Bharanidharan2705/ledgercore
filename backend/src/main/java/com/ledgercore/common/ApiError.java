package com.ledgercore.common;

import java.time.Instant;
import java.util.Map;

public record ApiError(
        String code,
        String message,
        int status,
        Instant timestamp,
        Map<String, String> fieldErrors
) {
    public ApiError(String code, String message, int status) {
        this(code, message, status, Instant.now(), Map.of());
    }
}
