package com.dailycollection.bachat.repository;

import com.dailycollection.bachat.entity.BachatCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface BachatCollectionRepository extends JpaRepository<BachatCollection, UUID> {

    boolean existsByBachatAccount_Id(UUID accountId);

    List<BachatCollection> findTop10ByBachatAccount_IdOrderByCollectionDateDescCreatedAtDesc(
            UUID accountId
    );

    List<BachatCollection> findAllByBachatAccount_IdAndCollectionDateLessThanEqual(
            UUID accountId,
            LocalDate asOfDate
    );

    @Query("""
            SELECT collection
            FROM BachatCollection collection
            JOIN FETCH collection.bachatAccount account
            JOIN FETCH collection.customer customer
            JOIN FETCH collection.collector collector
            JOIN FETCH collection.createdBy creator
            WHERE (:accountId IS NULL OR account.id = :accountId)
              AND (:collectorId IS NULL OR collector.id = :collectorId)
              AND (:dateFrom IS NULL OR collection.collectionDate >= :dateFrom)
              AND (:dateTo IS NULL OR collection.collectionDate <= :dateTo)
              AND (
                    :query = ''
                    OR LOWER(account.accountNumber) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR LOWER(customer.customerId) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR LOWER(customer.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
                    OR customer.mobile LIKE CONCAT('%', :query, '%')
                    OR LOWER(collector.username) LIKE LOWER(CONCAT('%', :query, '%'))
                  )
            """)
    Page<BachatCollection> findCollections(
            @Param("query") String query,
            @Param("accountId") UUID accountId,
            @Param("collectorId") Long collectorId,
            @Param("dateFrom") LocalDate dateFrom,
            @Param("dateTo") LocalDate dateTo,
            Pageable pageable
    );
}
