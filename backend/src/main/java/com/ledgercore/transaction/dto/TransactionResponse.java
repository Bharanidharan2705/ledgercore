package com.ledgercore.transaction.dto;

import com.ledgercore.ledger.LedgerEntryResponse;
import com.ledgercore.transaction.FinancialTransaction;
import com.ledgercore.transaction.TransactionStatus;
import com.ledgercore.transaction.TransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String reference,
        String idempotencyKey,
        TransactionType type,
        TransactionStatus status,
        BigDecimal amount,
        String currency,
        UUID sourceAccountId,
        String sourceAccountNumber,
        String sourceHolderName,
        UUID destinationAccountId,
        String destinationAccountNumber,
        String destinationHolderName,
        UUID relatedTransactionId,
        String description,
        String failureReason,
        Instant createdAt,
        Instant completedAt,
        List<LedgerEntryResponse> ledgerEntries
) {
    public static TransactionResponse from(FinancialTransaction tx) {
        return from(tx, List.of());
    }

    public static TransactionResponse from(FinancialTransaction tx, List<LedgerEntryResponse> entries) {
        return new TransactionResponse(
                tx.getId(),
                tx.getReference(),
                tx.getIdempotencyKey(),
                tx.getType(),
                tx.getStatus(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getSourceAccount() != null ? tx.getSourceAccount().getId() : null,
                tx.getSourceAccount() != null ? tx.getSourceAccount().getAccountNumber() : null,
                tx.getSourceAccount() != null ? tx.getSourceAccount().getHolderName() : null,
                tx.getDestinationAccount() != null ? tx.getDestinationAccount().getId() : null,
                tx.getDestinationAccount() != null ? tx.getDestinationAccount().getAccountNumber() : null,
                tx.getDestinationAccount() != null ? tx.getDestinationAccount().getHolderName() : null,
                tx.getRelatedTransaction() != null ? tx.getRelatedTransaction().getId() : null,
                tx.getDescription(),
                tx.getFailureReason(),
                tx.getCreatedAt(),
                tx.getCompletedAt(),
                entries
        );
    }
}
