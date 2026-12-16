package com.ledgercore.account.dto;

import com.ledgercore.account.AccountStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateAccountStatusRequest(
        @NotNull(message = "Status is required")
        AccountStatus status,

        @Size(max = 255)
        String reason
) {
}
