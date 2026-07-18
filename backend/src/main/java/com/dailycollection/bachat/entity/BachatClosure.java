package com.dailycollection.bachat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "bachat_closure")
@Getter
@Setter
@NoArgsConstructor
public class BachatClosure {

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "account_id", nullable = false, updatable = false, unique = true)
    private UUID accountId;

    @Column(name = "customer_id", nullable = false, updatable = false)
    private UUID customerId;

    @Column(name = "closure_date", nullable = false, updatable = false)
    private LocalDate closureDate;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal savings;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal penalty;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal interest;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal reward;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal settlement;

    @Column(updatable = false, length = 2000)
    private String remarks;

    @Column(name = "closed_by", nullable = false, updatable = false)
    private Long closedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
