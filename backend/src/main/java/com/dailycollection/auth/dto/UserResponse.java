package com.dailycollection.auth.dto;

import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import java.util.UUID;

public record UserResponse(
    UUID id,
    String username,
    String email,
    String fullName,
    UserRole role,
    UserStatus status
) {
}
