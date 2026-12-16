package com.ledgercore.transaction;

import com.ledgercore.account.Account;
import com.ledgercore.account.AccountRepository;
import com.ledgercore.account.AccountService;
import com.ledgercore.account.AccountStatus;
import com.ledgercore.audit.AuditService;
import com.ledgercore.common.BusinessException;
import com.ledgercore.common.InsufficientBalanceException;
import com.ledgercore.common.ResourceNotFoundException;
import com.ledgercore.ledger.LedgerEntryRepository;
import com.ledgercore.ledger.LedgerEntryResponse;
import com.ledgercore.ledger.LedgerService;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import com.ledgercore.transaction.dto.ReversalRequest;
import com.ledgercore.transaction.dto.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransactionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter REF_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final LedgerService ledgerService;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuditService auditService;
    private final TransactionTemplate requiresNewTx;

    public TransactionService(
            TransactionRepository transactionRepository,
            AccountRepository accountRepository,
            AccountService accountService,
            LedgerService ledgerService,
            LedgerEntryRepository ledgerEntryRepository,
            AuditService auditService,
            PlatformTransactionManager transactionManager
    ) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.ledgerService = ledgerService;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditService = auditService;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional
    public TransactionResponse executeTransaction(CreateTransactionRequest request) {
        String key = request.idempotencyKey().trim();
        Optional<FinancialTransaction> existing = transactionRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            return handleIdempotentReplay(existing.get(), request);
        }

        validateRequestShape(request);

        BigDecimal normalizedAmount = request.amount().setScale(4, RoundingMode.HALF_UP);
        String currency = (request.currency() == null || request.currency().isBlank()) ? "INR" : request.currency();

        Account debitAccount;
        Account creditAccount;
        Account persistedSource = null;
        Account persistedDest = null;

        switch (request.type()) {
            case DEPOSIT -> {
                UUID clearingId = accountService.getOrCreateSystemClearingAccountId();
                Account[] locked = lockTwoInOrder(clearingId, request.destinationAccountId());
                Account clearing = locked[0];
                Account dest = locked[1];
                validateOperationalActive(dest, "Destination");
                validateCurrency(dest, currency);
                debitAccount = clearing;
                creditAccount = dest;
                persistedDest = dest;
            }
            case WITHDRAWAL -> {
                UUID clearingId = accountService.getOrCreateSystemClearingAccountId();
                Account[] locked = lockTwoInOrder(request.sourceAccountId(), clearingId);
                Account src = locked[0];
                Account clearing = locked[1];
                validateOperationalActive(src, "Source");
                validateCurrency(src, currency);
                if (src.getBalance().compareTo(normalizedAmount) < 0) {
                    recordFailedAttempt(key, TransactionType.WITHDRAWAL, normalizedAmount, currency,
                            src.getId(), null, request.description(),
                            "Insufficient balance in " + src.getAccountNumber() + " (available: " + src.getBalance() + ")");
                    throw new InsufficientBalanceException(
                            "Insufficient balance in account " + src.getAccountNumber() + ": available " + src.getBalance() + ", requested " + normalizedAmount
                    );
                }
                debitAccount = src;
                creditAccount = clearing;
                persistedSource = src;
            }
            case TRANSFER -> {
                if (request.sourceAccountId().equals(request.destinationAccountId())) {
                    throw new BusinessException("SAME_ACCOUNT_TRANSFER", "Source and destination accounts must differ", HttpStatus.BAD_REQUEST);
                }
                Account[] locked = lockTwoInOrder(request.sourceAccountId(), request.destinationAccountId());
                Account src = locked[0];
                Account dest = locked[1];

                validateOperationalActive(src, "Source");
                validateOperationalActive(dest, "Destination");
                validateCurrency(src, currency);
                validateCurrency(dest, currency);

                if (src.getBalance().compareTo(normalizedAmount) < 0) {
                    recordFailedAttempt(key, TransactionType.TRANSFER, normalizedAmount, currency,
                            src.getId(), dest.getId(), request.description(),
                            "Insufficient balance in " + src.getAccountNumber() + " (available: " + src.getBalance() + ")");
                    throw new InsufficientBalanceException(
                            "Insufficient balance in account " + src.getAccountNumber() + ": available " + src.getBalance() + ", requested " + normalizedAmount
                    );
                }
                debitAccount = src;
                creditAccount = dest;
                persistedSource = src;
                persistedDest = dest;
            }
            default -> throw new BusinessException(
                    "UNSUPPORTED_DIRECT_TYPE",
                    "Use dedicated /reverse or /refund endpoints for REVERSAL and REFUND transactions",
                    HttpStatus.BAD_REQUEST
            );
        }

        FinancialTransaction tx = new FinancialTransaction(
                generateReference(),
                key,
                request.type(),
                normalizedAmount,
                currency,
                persistedSource,
                persistedDest,
                null,
                request.description() == null ? null : request.description().trim()
        );
        tx.markCompleted();
        FinancialTransaction savedTx = transactionRepository.save(tx);

        ledgerService.postBalancedPair(savedTx, debitAccount, creditAccount, normalizedAmount);
        accountRepository.saveAll(List.of(debitAccount, creditAccount));

        auditService.record(
                "ops-console",
                "TRANSACTION_" + savedTx.getType().name(),
                "TRANSACTION",
                savedTx.getId().toString(),
                TransactionStatus.PENDING.name(),
                TransactionStatus.COMPLETED.name(),
                "Executed " + savedTx.getReference() + " (" + savedTx.getType() + ") for " + normalizedAmount + " " + currency
        );

        List<LedgerEntryResponse> entries = ledgerEntryRepository.findByTransactionId(savedTx.getId())
                .stream().map(LedgerEntryResponse::from).toList();
        return TransactionResponse.from(savedTx, entries);
    }

    @Transactional
    public TransactionResponse reverseOrRefund(UUID originalTxId, TransactionType compensationType, ReversalRequest request) {
        if (compensationType != TransactionType.REVERSAL && compensationType != TransactionType.REFUND) {
            throw new IllegalArgumentException("Compensation type must be REVERSAL or REFUND");
        }

        String key = request.idempotencyKey().trim();
        Optional<FinancialTransaction> existing = transactionRepository.findByIdempotencyKey(key);
        if (existing.isPresent()) {
            FinancialTransaction replay = existing.get();
            if (replay.getRelatedTransaction() != null && !replay.getRelatedTransaction().getId().equals(originalTxId)) {
                throw new BusinessException("IDEMPOTENCY_CONFLICT", "Idempotency key already used for another transaction", HttpStatus.CONFLICT);
            }
            return getTransactionWithEntries(replay.getId());
        }

        FinancialTransaction original = transactionRepository.findById(originalTxId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + originalTxId));

        if (original.getStatus() != TransactionStatus.COMPLETED) {
            throw new BusinessException(
                    "INVALID_REVERSAL_STATE",
                    "Only COMPLETED transactions can be reversed or refunded (current status: " + original.getStatus() + ")",
                    HttpStatus.CONFLICT
            );
        }
        if (original.getType() == TransactionType.REVERSAL || original.getType() == TransactionType.REFUND) {
            throw new BusinessException("CANNOT_REVERSE_COMPENSATION", "Reversal/refund transactions cannot be reversed again", HttpStatus.CONFLICT);
        }

        UUID clearingId = accountService.getOrCreateSystemClearingAccountId();
        UUID origDebitId = original.getSourceAccount() != null ? original.getSourceAccount().getId() : clearingId;
        UUID origCreditId = original.getDestinationAccount() != null ? original.getDestinationAccount().getId() : clearingId;

        Account[] locked = lockTwoInOrder(origDebitId, origCreditId);
        Account reverseCredit = locked[0];
        Account reverseDebit = locked[1];

        if (!reverseDebit.isAllowNegative() && reverseDebit.getBalance().compareTo(original.getAmount()) < 0) {
            throw new InsufficientBalanceException(
                    "Cannot reverse " + original.getReference() + ": account " + reverseDebit.getAccountNumber() + " lacks sufficient balance"
            );
        }

        original.markReversed();
        transactionRepository.save(original);

        String note = (request.reason() != null && !request.reason().isBlank())
                ? request.reason().trim()
                : compensationType.name() + " of " + original.getReference();

        FinancialTransaction comp = new FinancialTransaction(
                generateReference(),
                key,
                compensationType,
                original.getAmount(),
                original.getCurrency(),
                original.getDestinationAccount(),
                original.getSourceAccount(),
                original,
                note
        );
        comp.markCompleted();
        FinancialTransaction savedComp = transactionRepository.save(comp);

        ledgerService.postBalancedPair(savedComp, reverseDebit, reverseCredit, original.getAmount());
        accountRepository.saveAll(List.of(reverseDebit, reverseCredit));

        auditService.record(
                "ops-console",
                "TRANSACTION_" + compensationType.name(),
                "TRANSACTION",
                original.getId().toString(),
                TransactionStatus.COMPLETED.name(),
                TransactionStatus.REVERSED.name(),
                compensationType.name() + " " + savedComp.getReference() + " reversed original " + original.getReference()
        );

        List<LedgerEntryResponse> entries = ledgerEntryRepository.findByTransactionId(savedComp.getId())
                .stream().map(LedgerEntryResponse::from).toList();
        return TransactionResponse.from(savedComp, entries);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> searchTransactions(TransactionType type, TransactionStatus status,
                                                        UUID accountId, String query, int page, int size) {
        String cleanQuery = (query == null || query.isBlank()) ? "" : query.trim();
        return transactionRepository.search(type, status, accountId, cleanQuery, PageRequest.of(page, Math.min(size, 100)))
                .map(TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransactionWithEntries(UUID id) {
        FinancialTransaction tx = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + id));
        List<LedgerEntryResponse> entries = ledgerEntryRepository.findByTransactionId(tx.getId())
                .stream().map(LedgerEntryResponse::from).toList();
        return TransactionResponse.from(tx, entries);
    }

    private TransactionResponse handleIdempotentReplay(FinancialTransaction existing, CreateTransactionRequest req) {
        BigDecimal normalized = req.amount().setScale(4, RoundingMode.HALF_UP);
        UUID existingSourceId = existing.getSourceAccount() != null ? existing.getSourceAccount().getId() : null;
        UUID existingDestId = existing.getDestinationAccount() != null ? existing.getDestinationAccount().getId() : null;

        boolean payloadMatches = existing.getType() == req.type()
                && existing.getAmount().compareTo(normalized) == 0
                && Objects.equals(existingSourceId, req.sourceAccountId())
                && Objects.equals(existingDestId, req.destinationAccountId());

        if (!payloadMatches) {
            throw new BusinessException(
                    "IDEMPOTENCY_CONFLICT",
                    "Idempotency key '" + req.idempotencyKey() + "' was already used with different transaction parameters",
                    HttpStatus.CONFLICT
            );
        }
        if (existing.getStatus() == TransactionStatus.FAILED) {
            throw new InsufficientBalanceException(
                    existing.getFailureReason() != null ? existing.getFailureReason() : "Previous attempt with this idempotency key failed"
            );
        }
        List<LedgerEntryResponse> entries = ledgerEntryRepository.findByTransactionId(existing.getId())
                .stream().map(LedgerEntryResponse::from).toList();
        return TransactionResponse.from(existing, entries);
    }

    private void recordFailedAttempt(String idempotencyKey, TransactionType type, BigDecimal amount, String currency,
                                     UUID sourceAccountId, UUID destinationAccountId, String description, String reason) {
        requiresNewTx.executeWithoutResult(status -> {
            Account src = sourceAccountId != null ? accountRepository.findById(sourceAccountId).orElse(null) : null;
            Account dest = destinationAccountId != null ? accountRepository.findById(destinationAccountId).orElse(null) : null;
            FinancialTransaction failed = new FinancialTransaction(
                    generateReference(),
                    idempotencyKey,
                    type,
                    amount,
                    currency,
                    src,
                    dest,
                    null,
                    description
            );
            failed.markFailed(reason);
            FinancialTransaction saved = transactionRepository.save(failed);
            auditService.record(
                    "ops-console",
                    "TRANSACTION_FAILED",
                    "TRANSACTION",
                    saved.getId().toString(),
                    TransactionStatus.PENDING.name(),
                    TransactionStatus.FAILED.name(),
                    reason
            );
        });
    }

    private Account[] lockTwoInOrder(UUID firstRoleId, UUID secondRoleId) {
        UUID lowId = firstRoleId.compareTo(secondRoleId) < 0 ? firstRoleId : secondRoleId;
        UUID highId = lowId.equals(firstRoleId) ? secondRoleId : firstRoleId;

        Account lowLocked = lockAccount(lowId);
        Account highLocked = lockAccount(highId);

        Account first = lowId.equals(firstRoleId) ? lowLocked : highLocked;
        Account second = lowId.equals(firstRoleId) ? highLocked : lowLocked;
        return new Account[]{first, second};
    }

    private Account lockAccount(UUID id) {
        return accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + id));
    }

    private static void validateRequestShape(CreateTransactionRequest req) {
        switch (req.type()) {
            case DEPOSIT -> {
                if (req.destinationAccountId() == null) {
                    throw new BusinessException("DESTINATION_REQUIRED", "Destination account is required for DEPOSIT", HttpStatus.BAD_REQUEST);
                }
            }
            case WITHDRAWAL -> {
                if (req.sourceAccountId() == null) {
                    throw new BusinessException("SOURCE_REQUIRED", "Source account is required for WITHDRAWAL", HttpStatus.BAD_REQUEST);
                }
            }
            case TRANSFER -> {
                if (req.sourceAccountId() == null || req.destinationAccountId() == null) {
                    throw new BusinessException("ACCOUNTS_REQUIRED", "Both source and destination accounts are required for TRANSFER", HttpStatus.BAD_REQUEST);
                }
            }
            default -> {
            }
        }
    }

    private static void validateOperationalActive(Account account, String label) {
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BusinessException(
                    "ACCOUNT_NOT_ACTIVE",
                    label + " account " + account.getAccountNumber() + " is " + account.getStatus(),
                    HttpStatus.CONFLICT
            );
        }
    }

    private static void validateCurrency(Account account, String currency) {
        if (!account.getCurrency().equalsIgnoreCase(currency)) {
            throw new BusinessException(
                    "CURRENCY_MISMATCH",
                    "Account currency " + account.getCurrency() + " does not match transaction currency " + currency,
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    private static String generateReference() {
        String datePart = LocalDate.now().format(REF_DATE);
        int rand = 100000 + RANDOM.nextInt(900000);
        return "TXN-" + datePart + "-" + rand;
    }
}
