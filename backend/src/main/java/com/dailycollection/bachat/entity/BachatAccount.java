package com.dailycollection.bachat.entity;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.customer.entity.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "bachat_account")
@Getter
@Setter
@NoArgsConstructor
public class BachatAccount {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "account_number", nullable = false, unique = true, updatable = false, length = 20)
    private String accountNumber;

    @Column(name = "daily_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal dailyAmount;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "expected_end_date", nullable = false)
    private LocalDate expectedEndDate;

    @Column(name = "duration_months", nullable = false)
    private Integer durationMonths;

    @Column(name = "configured_reward_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal configuredRewardAmount;

    @Column(name = "interest_eligibility_months", nullable = false)
    private Integer interestEligibilityMonths;

    @Column(name = "interest_percentage", nullable = false, precision = 7, scale = 4)
    private BigDecimal interestPercentage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BachatAccountStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private AppUser createdBy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "updated_by", nullable = false)
    private AppUser updatedBy;

    @Column(length = 2000)
    private String remarks;
}
