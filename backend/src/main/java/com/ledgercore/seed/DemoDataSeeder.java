package com.ledgercore.seed;

import com.ledgercore.account.Account;
import com.ledgercore.account.AccountRepository;
import com.ledgercore.account.AccountStatus;
import com.ledgercore.account.AccountType;
import com.ledgercore.account.AccountService;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.account.dto.UpdateAccountStatusRequest;
import com.ledgercore.common.InsufficientBalanceException;
import com.ledgercore.reconciliation.ReconciliationService;
import com.ledgercore.transaction.TransactionService;
import com.ledgercore.transaction.TransactionType;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import com.ledgercore.transaction.dto.ReversalRequest;
import com.ledgercore.transaction.dto.TransactionResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final boolean seedEnabled;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final TransactionService transactionService;
    private final ReconciliationService reconciliationService;

    public DemoDataSeeder(
            @Value("${ledgercore.seed.enabled:true}") boolean seedEnabled,
            AccountRepository accountRepository,
            AccountService accountService,
            TransactionService transactionService,
            ReconciliationService reconciliationService
    ) {
        this.seedEnabled = seedEnabled;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.transactionService = transactionService;
        this.reconciliationService = reconciliationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        accountService.ensureSystemClearingAccount();
        if (!seedEnabled || accountRepository.count() > 1) {
            return;
        }
        seedDeterministicDemoData();
    }

    public void seedDeterministicDemoData() {
        log.info("Seeding deterministic LedgerCore demonstration dataset...");

        Account northstar = accountService.createAccount(new CreateAccountRequest(
                "Northstar Logistics Pvt Ltd", "treasury@northstarlogistics.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        Account kaveri = accountService.createAccount(new CreateAccountRequest(
                "Kaveri Retail Systems", "accounts@kaveriretail.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        Account meridian = accountService.createAccount(new CreateAccountRequest(
                "Meridian Cloud India", "billing@meridiancloud.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        Account ananya = accountService.createAccount(new CreateAccountRequest(
                "Ananya Deshmukh", "ananya.deshmukh@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));
        Account rohan = accountService.createAccount(new CreateAccountRequest(
                "Rohan Kulkarni", "rohan.kulkarni@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));
        Account meera = accountService.createAccount(new CreateAccountRequest(
                "Meera Nair", "meera.nair@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));

        TransactionResponse dep1 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-dep-northstar-1", TransactionType.DEPOSIT, new BigDecimal("485000.00"), "INR",
                null, northstar.getId(), "Initial treasury liquidity funding"));
        TransactionResponse dep2 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-dep-kaveri-1", TransactionType.DEPOSIT, new BigDecimal("215000.00"), "INR",
                null, kaveri.getId(), "Merchant settlement float"));
        transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-dep-meridian-1", TransactionType.DEPOSIT, new BigDecimal("340000.00"), "INR",
                null, meridian.getId(), "SaaS escrow reserve"));
        transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-dep-ananya-1", TransactionType.DEPOSIT, new BigDecimal("62500.00"), "INR",
                null, ananya.getId(), "Salary direct credit"));
        transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-dep-rohan-1", TransactionType.DEPOSIT, new BigDecimal("28400.00"), "INR",
                null, rohan.getId(), "Wallet top-up via NEFT"));

        TransactionResponse tr1 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-tr-1", TransactionType.TRANSFER, new BigDecimal("42500.00"), "INR",
                northstar.getId(), kaveri.getId(), "Warehouse fulfillment invoice #INV-8841"));
        TransactionResponse tr2 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-tr-2", TransactionType.TRANSFER, new BigDecimal("18900.00"), "INR",
                meridian.getId(), northstar.getId(), "Freight SLA credit settlement"));
        TransactionResponse tr3 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-tr-3", TransactionType.TRANSFER, new BigDecimal("4850.00"), "INR",
                ananya.getId(), kaveri.getId(), "Order #KR-20491 checkout"));

        // Duplicate transfer reversed cleanly for audit trail demonstration
        TransactionResponse dupTr = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-tr-dup", TransactionType.TRANSFER, new BigDecimal("3200.00"), "INR",
                rohan.getId(), meridian.getId(), "Duplicate subscription debit"));
        transactionService.reverseOrRefund(dupTr.id(), TransactionType.REVERSAL,
                new ReversalRequest("seed-rev-dup", "Duplicate debit reversed per customer dispute"));

        // Withdrawal
        TransactionResponse wdr1 = transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-wdr-1", TransactionType.WITHDRAWAL, new BigDecimal("12500.00"), "INR",
                kaveri.getId(), null, "Vendor payout via IMPS"));

        // Intentional failed withdrawal for overdraft protection visibility
        try {
            transactionService.executeTransaction(new CreateTransactionRequest(
                    "seed-fail-overdraft", TransactionType.WITHDRAWAL, new BigDecimal("95000.00"), "INR",
                    rohan.getId(), null, "Attempted payout exceeding available balance"));
        } catch (InsufficientBalanceException ignored) {
            // Expected seeded failure record
        }

        // Freeze one inactive customer account for status diversity
        accountService.updateStatus(meera.getId(), new UpdateAccountStatusRequest(
                AccountStatus.FROZEN, "Pending periodic KYC re-verification"));

        // Seed a realistic bank statement reconciliation batch with matched, discrepancy, unmatched, and duplicate rows
        LocalDate today = LocalDate.now();
        String csv = String.join("\n",
                "external_reference,transaction_reference,statement_date,amount,entry_direction",
                "BNK-STMT-9001," + dep1.reference() + "," + today + ",485000.00,CREDIT",
                "BNK-STMT-9002," + dep2.reference() + "," + today + ",215000.00,CREDIT",
                "BNK-STMT-9003," + tr1.reference() + "," + today + ",42500.00,DEBIT",
                "BNK-STMT-9004," + tr2.reference() + "," + today + ",18850.00,CREDIT",
                "BNK-STMT-9005," + wdr1.reference() + "," + today + ",12500.00,DEBIT",
                "BNK-STMT-9005," + wdr1.reference() + "," + today + ",12500.00,DEBIT",
                "BNK-STMT-9006,TXN-UNMATCHED-4410," + today + ",7450.00,CREDIT",
                "BNK-STMT-9007," + tr3.reference() + "," + today + ",4850.00,DEBIT"
        );
        reconciliationService.importStatementCsv("HDFC Treasury Settlement — " + today, "hdfc-settlement-" + today + ".csv", csv);

        log.info("LedgerCore demo dataset seeded successfully.");
    }
}
