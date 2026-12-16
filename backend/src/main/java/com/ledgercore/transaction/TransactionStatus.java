package com.ledgercore.transaction;

public enum TransactionStatus {
    PENDING,
    COMPLETED,
    FAILED,
    REVERSED;

    public boolean canTransitionTo(TransactionStatus target) {
        return switch (this) {
            case PENDING -> target == COMPLETED || target == FAILED;
            case COMPLETED -> target == REVERSED;
            case FAILED, REVERSED -> false;
        };
    }
}
