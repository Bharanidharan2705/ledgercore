package com.ledgercore.account;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByAccountNumber(String accountNumber);

    @Query("SELECT a.id FROM Account a WHERE a.accountNumber = :accountNumber")
    Optional<UUID> findIdByAccountNumber(@Param("accountNumber") String accountNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT a FROM Account a
            WHERE (:type IS NULL OR a.accountType = :type)
              AND (:status IS NULL OR a.status = :status)
              AND (:includeSystem = TRUE OR a.accountType IN ('CUSTOMER', 'BUSINESS'))
              AND (:query = '' OR LOWER(a.holderName) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(a.accountNumber) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(a.email, '')) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY a.createdAt DESC
            """)
    Page<Account> search(
            @Param("type") AccountType type,
            @Param("status") AccountStatus status,
            @Param("includeSystem") boolean includeSystem,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("SELECT COALESCE(SUM(a.balance), 0) FROM Account a WHERE a.accountType IN ('CUSTOMER', 'BUSINESS')")
    BigDecimal sumCustomerAndBusinessBalances();

    @Query("SELECT COUNT(a) FROM Account a WHERE a.accountType IN ('CUSTOMER', 'BUSINESS') AND a.status = :status")
    long countOperationalByStatus(@Param("status") AccountStatus status);

    List<Account> findByAccountTypeInOrderByHolderNameAsc(List<AccountType> types);
}
