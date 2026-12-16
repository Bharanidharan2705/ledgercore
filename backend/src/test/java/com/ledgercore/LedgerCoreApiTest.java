package com.ledgercore;

import com.ledgercore.account.AccountType;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.seed.DemoDataSeeder;
import com.ledgercore.transaction.TransactionType;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class LedgerCoreApiTest {

    @Autowired private TestRestTemplate restTemplate;
    @Autowired private DemoDataSeeder demoDataSeeder;

    @Test
    void restApiValidatesInputsPersistsTransactionsAndReturnsTrialBalance() {
        demoDataSeeder.seedDeterministicDemoData();

        ResponseEntity<Map> summaryResp = restTemplate.getForEntity("/api/v1/dashboard/summary", Map.class);
        assertThat(summaryResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(summaryResp.getBody()).containsEntry("ledgerBalanced", true);

        ResponseEntity<Map> trialResp = restTemplate.getForEntity("/api/v1/ledger/trial-balance", Map.class);
        assertThat(trialResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(trialResp.getBody()).containsEntry("balanced", true);

        // Invalid account request returns 400 with fieldErrors
        ResponseEntity<Map> invalidAcc = restTemplate.postForEntity(
                "/api/v1/accounts",
                new CreateAccountRequest("", "not-an-email", AccountType.CUSTOMER, "INR", new BigDecimal("-10")),
                Map.class
        );
        assertThat(invalidAcc.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(invalidAcc.getBody()).containsEntry("code", "VALIDATION_ERROR");

        // Create account via HTTP with opening deposit
        ResponseEntity<Map> createdAcc = restTemplate.postForEntity(
                "/api/v1/accounts",
                new CreateAccountRequest("HTTP Test Merchant", "http@example.in", AccountType.BUSINESS, "INR", new BigDecimal("5000.00")),
                Map.class
        );
        assertThat(createdAcc.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String accId = String.valueOf(createdAcc.getBody().get("id"));

        // Attempt overdraft via HTTP -> 422 Unprocessable Entity
        ResponseEntity<Map> overdraft = restTemplate.postForEntity(
                "/api/v1/transactions",
                new CreateTransactionRequest("http-overdraft-1", TransactionType.WITHDRAWAL, new BigDecimal("99000.00"),
                        "INR", java.util.UUID.fromString(accId), null, "HTTP Overdraft"),
                Map.class
        );
        assertThat(overdraft.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(overdraft.getBody()).containsEntry("code", "INSUFFICIENT_BALANCE");

        // Search endpoints with empty and non-empty query strings (verifies PostgreSQL parameter typing)
        assertThat(restTemplate.getForEntity("/api/v1/accounts", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/accounts?q=Northstar", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/transactions", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/transactions?q=TXN-", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/ledger/entries", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/ledger/entries?txRef=TXN-", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);

        // Audit logs reflect events
        ResponseEntity<Map> auditResp = restTemplate.getForEntity("/api/v1/audit-logs?size=5", Map.class);
        assertThat(auditResp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/api/v1/audit-logs?q=TRANSACTION", Map.class).getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
