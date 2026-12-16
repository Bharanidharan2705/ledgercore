package com.ledgercore.transaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReversalRequest(
        @NotBlank(message = "Idempotency key is required")
        @Size(max = 128)
        String idempotencyKey,

        @Size(max = 255)
        String reason
) {
}
