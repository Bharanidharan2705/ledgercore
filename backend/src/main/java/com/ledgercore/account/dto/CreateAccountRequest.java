package com.ledgercore.account.dto;

import com.ledgercore.account.AccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateAccountRequest(
        @NotBlank(message = "Holder name is required")
        @Size(max = 160)
        String holderName,

        @Email(message = "Email must be valid")
        @Size(max = 160)
        String email,

        @NotNull(message = "Account type is required")
        AccountType accountType,

        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO code")
        String currency,

        @DecimalMin(value = "0.00", message = "Opening deposit cannot be negative")
        BigDecimal openingDeposit
) {
}
