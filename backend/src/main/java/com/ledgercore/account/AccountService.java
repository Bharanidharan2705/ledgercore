package com.ledgercore.account;

import com.ledgercore.account.dto.AccountResponse;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.account.dto.UpdateAccountStatusRequest;
import com.ledgercore.audit.AuditService;
import com.ledgercore.common.BusinessException;
import com.ledgercore.common.ResourceNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    public static final String EXTERNAL_CLEARING_ACCOUNT_NUMBER = "LC-SYS-CLEARING-01";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepository;
    private final AuditService auditService;

    public AccountService(AccountRepository accountRepository, AuditService auditService) {
        this.accountRepository = accountRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Account ensureSystemClearingAccount() {
        return accountRepository.findByAccountNumber(EXTERNAL_CLEARING_ACCOUNT_NUMBER)
                .orElseGet(() -> {
                    Account sys = new Account(
                            EXTERNAL_CLEARING_ACCOUNT_NUMBER,
                            "External Settlement & Clearing Pool",
                            "clearing@ledgercore.internal",
                            AccountType.SYSTEM_CLEARING,
                            "INR",
                            BigDecimal.ZERO,
                            true
                    );
                    return accountRepository.save(sys);
                });
    }

    @Transactional
    public UUID getOrCreateSystemClearingAccountId() {
        return accountRepository.findIdByAccountNumber(EXTERNAL_CLEARING_ACCOUNT_NUMBER)
                .orElseGet(() -> ensureSystemClearingAccount().getId());
    }

    @Transactional
    public Account createAccount(CreateAccountRequest request) {
        if (request.accountType() == AccountType.SYSTEM_CLEARING || request.accountType() == AccountType.SYSTEM_FEE) {
            throw new BusinessException("INVALID_ACCOUNT_TYPE", "System accounts cannot be created via public API", HttpStatus.BAD_REQUEST);
        }
        String currency = (request.currency() == null || request.currency().isBlank()) ? "INR" : request.currency();
        String accountNumber = generateUniqueAccountNumber(request.accountType());

        Account account = new Account(
                accountNumber,
                request.holderName().trim(),
                request.email() == null ? null : request.email().trim(),
                request.accountType(),
                currency,
                BigDecimal.ZERO,
                false
        );
        Account saved = accountRepository.save(account);
        auditService.record(
                "ops-console",
                "ACCOUNT_CREATED",
                "ACCOUNT",
                saved.getId().toString(),
                null,
                saved.getStatus().name(),
                "Created " + saved.getAccountType() + " account " + saved.getAccountNumber() + " for " + saved.getHolderName()
        );
        return saved;
    }

    @Transactional(readOnly = true)
    public Account getAccount(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
    }

    @Transactional(readOnly = true)
    public Page<AccountResponse> searchAccounts(AccountType type, AccountStatus status, boolean includeSystem,
                                                String query, int page, int size) {
        String cleanQuery = (query == null || query.isBlank()) ? "" : query.trim();
        return accountRepository.search(type, status, includeSystem, cleanQuery, PageRequest.of(page, Math.min(size, 100)))
                .map(AccountResponse::from);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listOperationalAccounts() {
        return accountRepository.findByAccountTypeInOrderByHolderNameAsc(List.of(AccountType.CUSTOMER, AccountType.BUSINESS))
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Transactional
    public Account updateStatus(UUID id, UpdateAccountStatusRequest request) {
        Account account = accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));

        if (account.getAccountType() == AccountType.SYSTEM_CLEARING || account.getAccountType() == AccountType.SYSTEM_FEE) {
            throw new BusinessException("SYSTEM_ACCOUNT_IMMUTABLE", "System clearing account status cannot be modified", HttpStatus.BAD_REQUEST);
        }

        if (request.status() == AccountStatus.CLOSED && account.getBalance().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException(
                    "NON_ZERO_CLOSE",
                    "Account with positive balance (" + account.getBalance() + ") cannot be closed before settlement",
                    HttpStatus.CONFLICT
            );
        }

        AccountStatus previous = account.getStatus();
        account.setStatus(request.status());
        Account saved = accountRepository.save(account);

        auditService.record(
                "ops-console",
                "ACCOUNT_STATUS_CHANGED",
                "ACCOUNT",
                saved.getId().toString(),
                previous.name(),
                saved.getStatus().name(),
                request.reason() == null || request.reason().isBlank()
                        ? "Status changed from " + previous + " to " + saved.getStatus()
                        : request.reason().trim()
        );
        return saved;
    }

    private String generateUniqueAccountNumber(AccountType type) {
        String prefix = type == AccountType.BUSINESS ? "LC-BIZ-" : "LC-CUS-";
        for (int attempt = 0; attempt < 10; attempt++) {
            int num = 100000 + RANDOM.nextInt(900000);
            String candidate = prefix + num;
            if (accountRepository.findByAccountNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        return prefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
