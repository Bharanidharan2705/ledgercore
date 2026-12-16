package com.ledgercore;

import com.ledgercore.account.Account;
import com.ledgercore.account.AccountType;
import com.ledgercore.transaction.TransactionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransactionEngineUnitTest {

    @Test
    void accountDebitAndCreditMaintainFourDecimalScale() {
        Account acc = new Account("LC-CUS-100001", "Priya Sharma", "priya@example.in",
                AccountType.CUSTOMER, "INR", new BigDecimal("100.50"), false);

        acc.credit(new BigDecimal("24.505"));
        assertThat(acc.getBalance()).isEqualByComparingTo("125.0050");

        acc.debit(new BigDecimal("25.0050"));
        assertThat(acc.getBalance()).isEqualByComparingTo("100.0000");
    }

    @Test
    void nonNegativeAccountRejectsOverdraftDebit() {
        Account acc = new Account("LC-CUS-100002", "Arjun Mehta", "arjun@example.in",
                AccountType.CUSTOMER, "INR", new BigDecimal("50.00"), false);

        assertThatThrownBy(() -> acc.debit(new BigDecimal("50.01")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("non-negative");
    }

    @Test
    void clearingAccountAllowsNegativeContraBalance() {
        Account clearing = new Account("LC-SYS-CLEARING-01", "Clearing", null,
                AccountType.SYSTEM_CLEARING, "INR", BigDecimal.ZERO, true);

        clearing.debit(new BigDecimal("5000.00"));
        assertThat(clearing.getBalance()).isEqualByComparingTo("-5000.0000");
    }

    @Test
    void transactionStatusEnforcesValidStateMachineTransitions() {
        assertThat(TransactionStatus.PENDING.canTransitionTo(TransactionStatus.COMPLETED)).isTrue();
        assertThat(TransactionStatus.PENDING.canTransitionTo(TransactionStatus.FAILED)).isTrue();
        assertThat(TransactionStatus.PENDING.canTransitionTo(TransactionStatus.REVERSED)).isFalse();

        assertThat(TransactionStatus.COMPLETED.canTransitionTo(TransactionStatus.REVERSED)).isTrue();
        assertThat(TransactionStatus.COMPLETED.canTransitionTo(TransactionStatus.FAILED)).isFalse();

        assertThat(TransactionStatus.FAILED.canTransitionTo(TransactionStatus.COMPLETED)).isFalse();
        assertThat(TransactionStatus.REVERSED.canTransitionTo(TransactionStatus.COMPLETED)).isFalse();
    }
}
