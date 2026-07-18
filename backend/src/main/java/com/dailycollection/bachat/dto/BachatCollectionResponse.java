package com.dailycollection.bachat.dto;

import com.dailycollection.bachat.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BachatCollectionResponse(
        UUID id,
        UUID bachatAccountId,
        String accountNumber,
        UUID customerDatabaseId,
        String customerId,
        String customerName,
        LocalDate collectionDate,
        BigDecimal collectionAmount,
        PaymentMethod paymentMethod,
        String transactionReference,
        Long collectorId,
        String collectorUsername,
        String remarks,
        Instant createdAt,
        Long createdBy
) {
}
