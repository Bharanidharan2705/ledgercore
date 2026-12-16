package com.ledgercore.reconciliation;

public enum MatchStatus {
    MATCHED,
    UNMATCHED_EXTERNAL,
    AMOUNT_DISCREPANCY,
    DUPLICATE_STATEMENT,
    MANUALLY_RESOLVED
}
