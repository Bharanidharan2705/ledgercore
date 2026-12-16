package com.ledgercore.ledger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntryResponse(
        UUID id,
        UUID transactionId,
        String transactionReference,
        String transactionType,
        UUID accountId,
        String accountNumber,
        String accountHolderName,
        EntryType entryType,
        BigDecimal amount,
        BigDecimal balanceAfter,
        Instant createdAt
) {
    public static LedgerEntryResponse from(LedgerEntry entry) {
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getTransaction().getId(),
                entry.getTransaction().getReference(),
                entry.getTransaction().getType().name(),
                entry.getAccount().getId(),
                entry.getAccount().getAccountNumber(),
                entry.getAccount().getHolderName(),
                entry.getEntryType(),
                entry.getAmount(),
                entry.getBalanceAfter(),
                entry.getCreatedAt()
        );
    }
}
