package com.dailycollection.bachat.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBachatAccountRequest(
        @NotBlank(message = "Customer ID is required")
        String customerId,

        @NotNull(message = "Daily amount is required")
        @DecimalMin(value = "0.01", message = "Daily amount must be greater than zero")
        @Digits(integer = 17, fraction = 2, message = "Daily amount must have at most 2 decimal places")
        BigDecimal dailyAmount,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "Duration is required")
        @Positive(message = "Duration must be greater than zero")
        Integer durationMonths,

        @NotNull(message = "Configured reward amount is required")
        @DecimalMin(value = "0.00", message = "Configured reward amount must not be negative")
        @Digits(integer = 17, fraction = 2, message = "Configured reward amount must have at most 2 decimal places")
        BigDecimal configuredRewardAmount,

        @NotNull(message = "Interest eligibility months is required")
        @jakarta.validation.constraints.PositiveOrZero(
                message = "Interest eligibility months must not be negative"
        )
        Integer interestEligibilityMonths,

        @NotNull(message = "Interest percentage is required")
        @DecimalMin(value = "0.0000", message = "Interest percentage must not be negative")
        @Digits(integer = 3, fraction = 4, message = "Interest percentage must have at most 4 decimal places")
        BigDecimal interestPercentage,

        @Size(max = 2000, message = "Remarks must not exceed 2000 characters")
        String remarks
) {
}
