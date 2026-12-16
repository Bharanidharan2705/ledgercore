package com.ledgercore.ledger;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/entries")
    public Page<LedgerEntryResponse> listEntries(
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) EntryType entryType,
            @RequestParam(required = false) String txRef,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size
    ) {
        return ledgerService.searchEntries(accountId, entryType, txRef, page, size);
    }

    @GetMapping("/trial-balance")
    public LedgerService.LedgerBalanceSummary trialBalance() {
        return ledgerService.getTrialBalance();
    }
}
