package com.ledgercore;

import com.ledgercore.audit.AuditService;
import com.ledgercore.common.BusinessException;
import com.ledgercore.reconciliation.ReconciliationBatchRepository;
import com.ledgercore.reconciliation.ReconciliationRecordRepository;
import com.ledgercore.reconciliation.ReconciliationService;
import com.ledgercore.transaction.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class ReconciliationEngineUnitTest {

    @Mock private ReconciliationBatchRepository batchRepository;
    @Mock private ReconciliationRecordRepository recordRepository;
    @Mock private TransactionRepository transactionRepository;
    @Mock private AuditService auditService;

    private ReconciliationService reconciliationService;

    @BeforeEach
    void setUp() {
        reconciliationService = new ReconciliationService(
                batchRepository, recordRepository, transactionRepository, auditService);
    }

    @Test
    void parsesValidBankStatementCsv() {
        String csv = """
                external_reference,transaction_reference,statement_date,amount,entry_direction
                EXT-101,TXN-20261215-100001,2026-12-15,1250.50,CREDIT
                EXT-102,,2026-12-15,400.00,debit
                """;

        List<ReconciliationService.StatementRow> rows = reconciliationService.parseCsv(csv);
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).externalReference()).isEqualTo("EXT-101");
        assertThat(rows.get(0).amount()).isEqualByComparingTo("1250.5000");
        assertThat(rows.get(1).direction()).isEqualTo("DEBIT");
    }

    @Test
    void rejectsInvalidDirectionOrNegativeAmount() {
        String badDir = """
                external_reference,transaction_reference,statement_date,amount,entry_direction
                EXT-101,TXN-1,2026-12-15,100.00,WIRE
                """;
        assertThatThrownBy(() -> reconciliationService.parseCsv(badDir))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CREDIT or DEBIT");

        String negativeAmt = """
                external_reference,transaction_reference,statement_date,amount,entry_direction
                EXT-101,TXN-1,2026-12-15,-10.00,CREDIT
                """;
        assertThatThrownBy(() -> reconciliationService.parseCsv(negativeAmt))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("positive");
    }
}
