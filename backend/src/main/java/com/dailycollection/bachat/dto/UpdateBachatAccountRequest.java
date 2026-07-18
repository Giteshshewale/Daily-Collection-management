package com.dailycollection.bachat.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateBachatAccountRequest(
        @DecimalMin(value = "0.01", message = "Daily amount must be greater than zero")
        @Digits(integer = 17, fraction = 2, message = "Daily amount must have at most 2 decimal places")
        BigDecimal dailyAmount,

        LocalDate startDate,

        @Positive(message = "Duration must be greater than zero")
        Integer durationMonths,

        @DecimalMin(value = "0.00", message = "Configured reward amount must not be negative")
        @Digits(integer = 17, fraction = 2, message = "Configured reward amount must have at most 2 decimal places")
        BigDecimal configuredRewardAmount,

        @PositiveOrZero(message = "Interest eligibility months must not be negative")
        Integer interestEligibilityMonths,

        @DecimalMin(value = "0.0000", message = "Interest percentage must not be negative")
        @Digits(integer = 3, fraction = 4, message = "Interest percentage must have at most 4 decimal places")
        BigDecimal interestPercentage,

        @Size(max = 2000, message = "Remarks must not exceed 2000 characters")
        String remarks
) {
}
