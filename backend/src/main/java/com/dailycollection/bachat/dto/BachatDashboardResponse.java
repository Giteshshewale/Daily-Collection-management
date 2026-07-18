package com.dailycollection.bachat.dto;

import com.dailycollection.bachat.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BachatDashboardResponse(
        LocalDate calculatedAsOf,
        long totalActiveAccounts,
        long totalPermanentlyClosedAccounts,
        BigDecimal totalSavings,
        BigDecimal todayTotalCollections,
        BigDecimal totalPendingAmount,
        BigDecimal totalPenaltyAmount,
        long totalMissedMonths,
        BigDecimal totalInterestLiability,
        BigDecimal totalRewardLiability,
        long todayPendingCustomers,
        List<RecentCollection> recentCollections,
        List<TopPendingCustomer> topPendingCustomers
) {

    public record RecentCollection(
            UUID id,
            UUID accountId,
            String accountNumber,
            String customerId,
            String customerName,
            LocalDate collectionDate,
            BigDecimal collectionAmount,
            PaymentMethod paymentMethod,
            Long collectorId,
            String collectorUsername,
            Instant createdAt
    ) {
    }

    public record TopPendingCustomer(
            UUID customerDatabaseId,
            String customerId,
            String customerName,
            UUID accountId,
            String accountNumber,
            BigDecimal pendingAmount,
            long missedMonths
    ) {
    }
}
