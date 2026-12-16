package com.ledgercore.account;

import com.ledgercore.account.dto.AccountResponse;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.account.dto.UpdateAccountStatusRequest;
import com.ledgercore.transaction.TransactionService;
import com.ledgercore.transaction.TransactionType;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    @GetMapping
    public Page<AccountResponse> listAccounts(
            @RequestParam(required = false) AccountType type,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(defaultValue = "false") boolean includeSystem,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return accountService.searchAccounts(type, status, includeSystem, q, page, size);
    }

    @GetMapping("/operational")
    public List<AccountResponse> listOperationalAccounts() {
        return accountService.listOperationalAccounts();
    }

    @GetMapping("/{id}")
    public AccountResponse getAccount(@PathVariable UUID id) {
        return AccountResponse.from(accountService.getAccount(id));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        Account created = accountService.createAccount(request);
        if (request.openingDeposit() != null && request.openingDeposit().compareTo(BigDecimal.ZERO) > 0) {
            transactionService.executeTransaction(new CreateTransactionRequest(
                    "open-" + created.getId(),
                    TransactionType.DEPOSIT,
                    request.openingDeposit(),
                    created.getCurrency(),
                    null,
                    created.getId(),
                    "Opening account deposit"
            ));
            created = accountService.getAccount(created.getId());
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(AccountResponse.from(created));
    }

    @PatchMapping("/{id}/status")
    public AccountResponse updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateAccountStatusRequest request
    ) {
        return AccountResponse.from(accountService.updateStatus(id, request));
    }
}
