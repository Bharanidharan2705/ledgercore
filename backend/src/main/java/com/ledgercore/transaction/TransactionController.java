package com.ledgercore.transaction;

import com.ledgercore.transaction.dto.CreateTransactionRequest;
import com.ledgercore.transaction.dto.ReversalRequest;
import com.ledgercore.transaction.dto.TransactionResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public Page<TransactionResponse> listTransactions(
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return transactionService.searchTransactions(type, status, accountId, q, page, size);
    }

    @GetMapping("/{id}")
    public TransactionResponse getTransaction(@PathVariable UUID id) {
        return transactionService.getTransactionWithEntries(id);
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> createTransaction(@Valid @RequestBody CreateTransactionRequest request) {
        TransactionResponse response = transactionService.executeTransaction(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{id}/reverse")
    public TransactionResponse reverseTransaction(
            @PathVariable UUID id,
            @Valid @RequestBody ReversalRequest request
    ) {
        return transactionService.reverseOrRefund(id, TransactionType.REVERSAL, request);
    }

    @PostMapping("/{id}/refund")
    public TransactionResponse refundTransaction(
            @PathVariable UUID id,
            @Valid @RequestBody ReversalRequest request
    ) {
        return transactionService.reverseOrRefund(id, TransactionType.REFUND, request);
    }
}
