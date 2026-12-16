package com.ledgercore.transaction.dto;

import com.ledgercore.transaction.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransactionRequest(
        @NotBlank(message = "Idempotency key is required")
        @Size(max = 128)
        String idempotencyKey,

        @NotNull(message = "Transaction type is required")
        TransactionType type,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
        @Digits(integer = 15, fraction = 4, message = "Amount supports up to 4 decimal places")
        BigDecimal amount,

        @Size(min = 3, max = 3)
        String currency,

        UUID sourceAccountId,

        UUID destinationAccountId,

        @Size(max = 255)
        String description
) {
}
