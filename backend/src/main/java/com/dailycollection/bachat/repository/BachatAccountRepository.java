package com.dailycollection.bachat.repository;

import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;
import java.util.Optional;

public interface BachatAccountRepository extends JpaRepository<BachatAccount, UUID> {

    Optional<BachatAccount> findFirstByCustomer_CustomerIdIgnoreCaseOrderByCreatedAtDesc(
            String customerId
    );

    boolean existsByCustomer_IdAndStatus(UUID customerId, BachatAccountStatus status);

    boolean existsByCustomer_IdAndStatusAndIdNot(
            UUID customerId,
            BachatAccountStatus status,
            UUID accountId
    );

    @Query(value = "SELECT COALESCE(MAX(CAST(SUBSTRING(account_number, 4) AS UNSIGNED)), 0) + 1 FROM bachat_account", nativeQuery = true)
    long nextAccountNumber();

    @Query("""
            SELECT account
            FROM BachatAccount account
            JOIN FETCH account.customer customer
            WHERE (:status IS NULL OR account.status = :status)
            """)
    Page<BachatAccount> findAccounts(
            @Param("status") BachatAccountStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT account
            FROM BachatAccount account
            JOIN FETCH account.customer customer
            WHERE (:status IS NULL OR account.status = :status)
              AND (
                    LOWER(account.accountNumber) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR LOWER(customer.customerId) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR LOWER(customer.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR customer.mobile LIKE CONCAT('%', :query, '%')
                  )
            """)
    Page<BachatAccount> searchAccounts(
            @Param("query") String query,
            @Param("status") BachatAccountStatus status,
            Pageable pageable
    );
}
