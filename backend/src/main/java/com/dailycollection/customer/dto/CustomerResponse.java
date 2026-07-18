package com.dailycollection.customer.dto;

import com.dailycollection.customer.entity.CustomerStatus;
import java.time.Instant;
import java.util.UUID;

public record CustomerResponse(
    UUID id,
    String customerId,
    String fullName,
    String shopName,
    String ownerName,
    String mobile,
    String alternateMobile,
    String address,
    String aadhaarNumber,
    String panNumber,
    String photoUrl,
    CustomerStatus status,
    Instant createdAt,
    Instant updatedAt,
    Long createdBy,
    String notes
) {
}
