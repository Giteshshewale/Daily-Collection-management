package com.dailycollection.auth.dto;

import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;

public record UserResponse(
    Long id,
    String username,
    String email,
    String fullName,
    UserRole role,
    UserStatus status
) {
}
