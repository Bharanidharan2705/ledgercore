package com.ledgercore.account;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private UUID id;

    @Column(name = "account_number", nullable = false, unique = true, length = 32)
    private String accountNumber;

    @Column(name = "holder_name", nullable = false, length = 160)
    private String holderName;

    @Column(length = 160)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 32)
    private AccountType accountType;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Column(name = "allow_negative", nullable = false)
    private boolean allowNegative;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AccountStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Account() {
    }

    public Account(String accountNumber, String holderName, String email,
                   AccountType accountType, String currency, BigDecimal initialBalance, boolean allowNegative) {
        this.id = UUID.randomUUID();
        this.accountNumber = accountNumber;
        this.holderName = holderName;
        this.email = email;
        this.accountType = accountType;
        this.currency = currency;
        this.balance = initialBalance.setScale(4, RoundingMode.HALF_UP);
        this.allowNegative = allowNegative;
        this.status = AccountStatus.ACTIVE;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void credit(BigDecimal amount) {
        this.balance = this.balance.add(amount).setScale(4, RoundingMode.HALF_UP);
        this.updatedAt = Instant.now();
    }

    public void debit(BigDecimal amount) {
        BigDecimal next = this.balance.subtract(amount).setScale(4, RoundingMode.HALF_UP);
        if (!allowNegative && next.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Debit would violate non-negative balance constraint");
        }
        this.balance = next;
        this.updatedAt = Instant.now();
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getHolderName() { return holderName; }
    public String getEmail() { return email; }
    public AccountType getAccountType() { return accountType; }
    public String getCurrency() { return currency; }
    public BigDecimal getBalance() { return balance; }
    public boolean isAllowNegative() { return allowNegative; }
    public AccountStatus getStatus() { return status; }
    public long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
