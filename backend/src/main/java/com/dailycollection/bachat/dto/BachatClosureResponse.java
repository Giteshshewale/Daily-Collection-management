package com.dailycollection.bachat.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record BachatClosureResponse(
        UUID id,
        UUID accountId,
        UUID customerId,
        LocalDate closureDate,
        BigDecimal savings,
        BigDecimal pendingAmount,
        long missedMonths,
        BigDecimal penalty,
        BigDecimal interest,
        BigDecimal reward,
        BigDecimal settlement,
        String remarks,
        Long closedBy,
        Instant createdAt
) {
}
