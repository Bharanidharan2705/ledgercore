package com.ledgercore.reconciliation;

import com.ledgercore.common.BusinessException;
import com.ledgercore.reconciliation.dto.ReconciliationBatchResponse;
import com.ledgercore.reconciliation.dto.ReconciliationRecordResponse;
import com.ledgercore.reconciliation.dto.ResolveRecordRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/batches")
    public List<ReconciliationBatchResponse> listBatches() {
        return reconciliationService.listBatches();
    }

    @GetMapping("/batches/{batchId}/records")
    public List<ReconciliationRecordResponse> getRecords(@PathVariable UUID batchId) {
        return reconciliationService.getBatchRecords(batchId);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ReconciliationBatchResponse> importCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "batchName", required = false) String batchName
    ) {
        if (file.isEmpty()) {
            throw new BusinessException("EMPTY_FILE", "Uploaded CSV file is empty", HttpStatus.BAD_REQUEST);
        }
        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "statement.csv";
        if (!originalName.toLowerCase().endsWith(".csv")) {
            throw new BusinessException("UNSUPPORTED_FILE_TYPE", "Only .csv bank statements are supported", HttpStatus.BAD_REQUEST);
        }
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            ReconciliationBatchResponse batch = reconciliationService.importStatementCsv(batchName, originalName, content);
            return ResponseEntity.status(HttpStatus.CREATED).body(batch);
        } catch (IOException ex) {
            throw new BusinessException("READ_ERROR", "Unable to read uploaded CSV file", HttpStatus.BAD_REQUEST);
        }
    }

    @PatchMapping("/records/{recordId}/resolve")
    public ReconciliationRecordResponse resolveRecord(
            @PathVariable UUID recordId,
            @Valid @RequestBody ResolveRecordRequest request
    ) {
        return reconciliationService.resolveRecord(recordId, request);
    }

    @GetMapping("/batches/{batchId}/export")
    public ResponseEntity<byte[]> exportBatchCsv(@PathVariable UUID batchId) {
        String csv = reconciliationService.exportBatchReportCsv(batchId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reconciliation-" + batchId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
