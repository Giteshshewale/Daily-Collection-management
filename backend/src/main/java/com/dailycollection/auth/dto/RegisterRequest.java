package com.dailycollection.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.dailycollection.auth.entity.UserRole;

public record RegisterRequest(
    @NotBlank @Size(max = 80) String username,
    @NotBlank @Email @Size(max = 160) String email,
    @NotBlank String password,
    @NotBlank @Size(max = 160) String fullName,
    UserRole role
) {
}
