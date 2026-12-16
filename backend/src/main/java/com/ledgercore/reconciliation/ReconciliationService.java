package com.ledgercore.reconciliation;

import com.ledgercore.audit.AuditService;
import com.ledgercore.common.BusinessException;
import com.ledgercore.common.ResourceNotFoundException;
import com.ledgercore.reconciliation.dto.ReconciliationBatchResponse;
import com.ledgercore.reconciliation.dto.ReconciliationRecordResponse;
import com.ledgercore.reconciliation.dto.ResolveRecordRequest;
import com.ledgercore.transaction.FinancialTransaction;
import com.ledgercore.transaction.TransactionRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class ReconciliationService {

    private final ReconciliationBatchRepository batchRepository;
    private final ReconciliationRecordRepository recordRepository;
    private final TransactionRepository transactionRepository;
    private final AuditService auditService;

    public ReconciliationService(
            ReconciliationBatchRepository batchRepository,
            ReconciliationRecordRepository recordRepository,
            TransactionRepository transactionRepository,
            AuditService auditService
    ) {
        this.batchRepository = batchRepository;
        this.recordRepository = recordRepository;
        this.transactionRepository = transactionRepository;
        this.auditService = auditService;
    }

    @Transactional
    public ReconciliationBatchResponse importStatementCsv(String batchName, String fileName, String csvContent) {
        if (csvContent == null || csvContent.isBlank()) {
            throw new BusinessException("EMPTY_STATEMENT", "Bank statement CSV cannot be empty", HttpStatus.BAD_REQUEST);
        }

        ReconciliationBatch batch = batchRepository.save(new ReconciliationBatch(
                batchName == null || batchName.isBlank() ? "Statement Import " + LocalDate.now() : batchName.trim(),
                fileName == null || fileName.isBlank() ? "statement.csv" : fileName.trim(),
                "ops-console"
        ));

        Map<String, FinancialTransaction> internalByRef = new HashMap<>();
        for (FinancialTransaction tx : transactionRepository.findAllReconcilable()) {
            internalByRef.put(tx.getReference(), tx);
        }

        List<StatementRow> rows = parseCsv(csvContent);
        if (rows.isEmpty()) {
            throw new BusinessException("NO_STATEMENT_ROWS", "CSV statement contains no data rows", HttpStatus.BAD_REQUEST);
        }

        Set<String> seenExternalRefs = new HashSet<>();
        Set<String> seenTxRefs = new HashSet<>();
        List<ReconciliationRecord> entities = new ArrayList<>();

        int matched = 0;
        int unmatched = 0;
        int discrepancy = 0;
        int duplicate = 0;

        for (StatementRow row : rows) {
            boolean isDupExternal = !seenExternalRefs.add(row.externalReference());
            boolean isDupTxRef = row.transactionReference() != null && !row.transactionReference().isBlank()
                    && !seenTxRefs.add(row.transactionReference());

            FinancialTransaction internal = (row.transactionReference() != null && !row.transactionReference().isBlank())
                    ? internalByRef.get(row.transactionReference())
                    : null;

            MatchStatus status;
            if (isDupExternal || isDupTxRef) {
                status = MatchStatus.DUPLICATE_STATEMENT;
                duplicate++;
            } else if (internal == null) {
                status = MatchStatus.UNMATCHED_EXTERNAL;
                unmatched++;
            } else if (internal.getAmount().compareTo(row.amount()) != 0) {
                status = MatchStatus.AMOUNT_DISCREPANCY;
                discrepancy++;
            } else {
                status = MatchStatus.MATCHED;
                matched++;
            }

            entities.add(new ReconciliationRecord(
                    batch,
                    row.externalReference(),
                    row.transactionReference(),
                    row.statementDate(),
                    row.amount(),
                    internal != null ? internal.getAmount() : null,
                    row.direction(),
                    status,
                    internal
            ));
        }

        recordRepository.saveAll(entities);
        batch.updateCounts(entities.size(), matched, unmatched, discrepancy, duplicate);
        ReconciliationBatch savedBatch = batchRepository.save(batch);

        auditService.record(
                "ops-console",
                "RECONCILIATION_IMPORTED",
                "RECONCILIATION_BATCH",
                savedBatch.getId().toString(),
                null,
                "COMPLETED",
                String.format("Imported %s (%d rows: %d matched, %d unmatched, %d discrepancies, %d duplicates)",
                        savedBatch.getFileName(), entities.size(), matched, unmatched, discrepancy, duplicate)
        );

        return ReconciliationBatchResponse.from(savedBatch);
    }

    @Transactional(readOnly = true)
    public List<ReconciliationBatchResponse> listBatches() {
        return batchRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(ReconciliationBatchResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReconciliationRecordResponse> getBatchRecords(UUID batchId) {
        if (!batchRepository.existsById(batchId)) {
            throw new ResourceNotFoundException("Reconciliation batch not found: " + batchId);
        }
        return recordRepository.findByBatchIdWithTransaction(batchId)
                .stream()
                .map(ReconciliationRecordResponse::from)
                .toList();
    }

    @Transactional
    public ReconciliationRecordResponse resolveRecord(UUID recordId, ResolveRecordRequest request) {
        ReconciliationRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Reconciliation record not found: " + recordId));

        if (record.getMatchStatus() == MatchStatus.MATCHED || record.getMatchStatus() == MatchStatus.MANUALLY_RESOLVED) {
            throw new BusinessException("ALREADY_RECONCILED", "Record is already reconciled", HttpStatus.CONFLICT);
        }

        FinancialTransaction linkedTx = null;
        if (request.transactionId() != null) {
            linkedTx = transactionRepository.findById(request.transactionId())
                    .orElseThrow(() -> new ResourceNotFoundException("Linked transaction not found: " + request.transactionId()));
        }

        String prev = record.getMatchStatus().name();
        record.resolveManually(linkedTx, request.note().trim());
        ReconciliationRecord saved = recordRepository.save(record);

        auditService.record(
                "ops-console",
                "RECONCILIATION_MANUAL_RESOLVE",
                "RECONCILIATION_RECORD",
                saved.getId().toString(),
                prev,
                MatchStatus.MANUALLY_RESOLVED.name(),
                "Resolved " + saved.getExternalReference() + ": " + request.note().trim()
        );

        return ReconciliationRecordResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public String exportBatchReportCsv(UUID batchId) {
        if (!batchRepository.existsById(batchId)) {
            throw new ResourceNotFoundException("Reconciliation batch not found: " + batchId);
        }
        List<ReconciliationRecord> records = recordRepository.findByBatchIdWithTransaction(batchId);
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT.builder()
                .setHeader("external_reference", "transaction_reference", "statement_date",
                        "statement_amount", "internal_amount", "entry_direction",
                        "match_status", "resolution_note", "resolved_at")
                .build())) {
            for (ReconciliationRecord r : records) {
                printer.printRecord(
                        r.getExternalReference(),
                        r.getTransactionReference() != null ? r.getTransactionReference() : "",
                        r.getStatementDate(),
                        r.getStatementAmount(),
                        r.getInternalAmount() != null ? r.getInternalAmount() : "",
                        r.getEntryDirection(),
                        r.getMatchStatus().name(),
                        r.getResolutionNote() != null ? r.getResolutionNote() : "",
                        r.getResolvedAt() != null ? r.getResolvedAt() : ""
                );
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate CSV report", ex);
        }
        return writer.toString();
    }

    public List<StatementRow> parseCsv(String csvContent) {
        List<StatementRow> rows = new ArrayList<>();
        try (Reader reader = new StringReader(csvContent);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setTrim(true)
                     .setIgnoreEmptyLines(true)
                     .build()
                     .parse(reader)) {

            for (CSVRecord rec : parser) {
                String extRef = requiredField(rec, "external_reference");
                String txRef = rec.isMapped("transaction_reference") ? rec.get("transaction_reference") : "";
                LocalDate date = LocalDate.parse(requiredField(rec, "statement_date"));
                BigDecimal amount = new BigDecimal(requiredField(rec, "amount")).setScale(4, RoundingMode.HALF_UP);
                if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BusinessException("INVALID_STATEMENT_AMOUNT",
                            "Statement amount must be positive for " + extRef, HttpStatus.BAD_REQUEST);
                }
                String dir = requiredField(rec, "entry_direction").toUpperCase(Locale.ROOT);
                if (!dir.equals("CREDIT") && !dir.equals("DEBIT")) {
                    throw new BusinessException("INVALID_DIRECTION",
                            "entry_direction must be CREDIT or DEBIT for " + extRef, HttpStatus.BAD_REQUEST);
                }
                rows.add(new StatementRow(extRef, txRef, date, amount, dir));
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("INVALID_CSV_FORMAT", "Failed to parse statement CSV: " + ex.getMessage(), HttpStatus.BAD_REQUEST);
        }
        return rows;
    }

    private static String requiredField(CSVRecord rec, String name) {
        if (!rec.isMapped(name) || rec.get(name) == null || rec.get(name).isBlank()) {
            throw new BusinessException("MISSING_CSV_COLUMN", "Missing required CSV field '" + name + "' at row " + rec.getRecordNumber(), HttpStatus.BAD_REQUEST);
        }
        return rec.get(name).trim();
    }

    public record StatementRow(
            String externalReference,
            String transactionReference,
            LocalDate statementDate,
            BigDecimal amount,
            String direction
    ) {
    }
}
