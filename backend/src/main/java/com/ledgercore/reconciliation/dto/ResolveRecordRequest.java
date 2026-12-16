package com.ledgercore.reconciliation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ResolveRecordRequest(
        UUID transactionId,

        @NotBlank(message = "Resolution note is required")
        @Size(max = 255)
        String note
) {
}
