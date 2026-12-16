package com.ledgercore.seed;

import com.ledgercore.account.AccountRepository;
import com.ledgercore.audit.AuditLogRepository;
import com.ledgercore.ledger.LedgerEntryRepository;
import com.ledgercore.reconciliation.ReconciliationBatchRepository;
import com.ledgercore.reconciliation.ReconciliationRecordRepository;
import com.ledgercore.transaction.TransactionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class SystemAdminController {

    private final boolean seedEnabled;
    private final ReconciliationRecordRepository reconciliationRecordRepository;
    private final ReconciliationBatchRepository reconciliationBatchRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionRepository transactionRepository;
    private final AuditLogRepository auditLogRepository;
    private final AccountRepository accountRepository;
    private final DemoDataSeeder demoDataSeeder;

    public SystemAdminController(
            @Value("${ledgercore.seed.enabled:true}") boolean seedEnabled,
            ReconciliationRecordRepository reconciliationRecordRepository,
            ReconciliationBatchRepository reconciliationBatchRepository,
            LedgerEntryRepository ledgerEntryRepository,
            TransactionRepository transactionRepository,
            AuditLogRepository auditLogRepository,
            AccountRepository accountRepository,
            DemoDataSeeder demoDataSeeder
    ) {
        this.seedEnabled = seedEnabled;
        this.reconciliationRecordRepository = reconciliationRecordRepository;
        this.reconciliationBatchRepository = reconciliationBatchRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.transactionRepository = transactionRepository;
        this.auditLogRepository = auditLogRepository;
        this.accountRepository = accountRepository;
        this.demoDataSeeder = demoDataSeeder;
    }

    @PostMapping("/reset-demo")
    @Transactional
    public ResponseEntity<Map<String, String>> resetDemo() {
        if (!seedEnabled) {
            return ResponseEntity.badRequest().body(Map.of("status", "Demo seeding is disabled"));
        }
        reconciliationRecordRepository.deleteAllInBatch();
        reconciliationBatchRepository.deleteAllInBatch();
        ledgerEntryRepository.deleteAllInBatch();
        transactionRepository.deleteAllInBatch();
        auditLogRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();

        demoDataSeeder.seedDeterministicDemoData();
        return ResponseEntity.ok(Map.of("status", "reset_completed"));
    }
}
