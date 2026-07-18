package com.dailycollection.auth.service;

import com.dailycollection.common.audit.AuditService;
import com.dailycollection.auth.dto.AuthResponse;
import com.dailycollection.auth.dto.LoginRequest;
import com.dailycollection.auth.dto.RegisterRequest;
import com.dailycollection.auth.dto.UserResponse;
import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.exception.ConflictException;
import com.dailycollection.security.CurrentUserPrincipal;
import com.dailycollection.security.JwtProperties;
import com.dailycollection.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository userRepository;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    public AuthResponse login(LoginRequest request) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.usernameOrEmail(), request.password())
            );
            CurrentUserPrincipal principal = (CurrentUserPrincipal) authentication.getPrincipal();
            AppUser user = userRepository.findById(principal.getId())
                .orElseThrow();
            if (user.getStatus() != UserStatus.ACTIVE) {
                throw new org.springframework.security.authentication.DisabledException("User is disabled.");
            }
            SecurityContextHolder.getContext().setAuthentication(authentication);
            auditService.record(user, "LOGIN_SUCCESS");
            return response(principal, user);
        } catch (RuntimeException exception) {
            auditService.record(request.usernameOrEmail(), "LOGIN_FAILED");
            throw exception;
        }
    }

    public void recordLogout(Long userId, String username) {
        auditService.record(userId, username, "LOGOUT_SUCCESS");
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsernameIgnoreCase(request.username())) {
            throw new ConflictException("Username is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new ConflictException("Email is already registered.");
        }

        AppUser user = new AppUser();
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role() == null ? UserRole.COLLECTOR : request.role());
        user.setStatus(UserStatus.ACTIVE);

        AppUser saved = userRepository.save(user);
        auditService.record(saved, "USER_REGISTERED");

        CurrentUserPrincipal principal = new CurrentUserPrincipal(saved);
        return response(principal, saved);
    }

    private AuthResponse response(CurrentUserPrincipal principal, AppUser user) {
        return new AuthResponse(
            jwtService.createAccessToken(principal),
            "Bearer",
            jwtProperties.accessTokenTtlMinutes() * 60,
            new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus()
            )
        );
    }
}
