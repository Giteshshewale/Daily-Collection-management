package com.dailycollection.bachat.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.dailycollection.bachat.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@JsonIgnoreProperties(value = "collectorId")
public record CreateBachatCollectionRequest(
        @NotNull(message = "Bachat account ID is required")
        UUID bachatAccountId,

        @NotNull(message = "Collection date is required")
        LocalDate collectionDate,

        @NotNull(message = "Collection amount is required")
        @DecimalMin(value = "0.01", message = "Collection amount must be greater than zero")
        @Digits(integer = 17, fraction = 2, message = "Collection amount must have at most 2 decimal places")
        BigDecimal collectionAmount,

        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,

        @Size(max = 100, message = "Transaction reference must not exceed 100 characters")
        String transactionReference,

        @Size(max = 2000, message = "Remarks must not exceed 2000 characters")
        String remarks
) {
}
