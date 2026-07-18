package com.dailycollection.bachat.dto;

import com.dailycollection.bachat.entity.BachatAccountStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BachatAccountResponse(
        UUID id,
        String accountNumber,
        UUID customerDatabaseId,
        String customerId,
        String customerName,
        BigDecimal dailyAmount,
        LocalDate startDate,
        LocalDate expectedEndDate,
        Integer durationMonths,
        BigDecimal configuredRewardAmount,
        Integer interestEligibilityMonths,
        BigDecimal interestPercentage,
        BachatAccountStatus status,
        Instant createdAt,
        Instant updatedAt,
        Long createdBy,
        Long updatedBy,
        String remarks
) {
}
