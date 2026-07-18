package com.dailycollection.bachat.dto;

import com.dailycollection.bachat.entity.PaymentMethod;
import com.dailycollection.customer.dto.CustomerResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BachatProfileResponse(
        CustomerResponse customer,
        BachatAccountResponse account,
        LocalDate calculatedAsOf,
        BigDecimal currentSavings,
        BigDecimal pendingAmount,
        long missedMonths,
        BigDecimal penalty,
        BigDecimal interest,
        BigDecimal reward,
        BigDecimal settlement,
        List<RecentCollection> recentCollections
) {

    public record RecentCollection(
            UUID id,
            LocalDate collectionDate,
            BigDecimal collectionAmount,
            PaymentMethod paymentMethod,
            String transactionReference,
            UUID collectorId,
            String collectorUsername,
            String remarks,
            Instant createdAt
    ) {
    }
}
