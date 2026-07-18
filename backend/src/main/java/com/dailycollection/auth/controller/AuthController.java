package com.dailycollection.auth.controller;

import com.dailycollection.auth.dto.AuthResponse;
import com.dailycollection.auth.dto.LoginRequest;
import com.dailycollection.auth.dto.RegisterRequest;
import com.dailycollection.auth.service.AuthService;
import com.dailycollection.common.response.ApiResponse;
import com.dailycollection.util.RequestContext;
import com.dailycollection.security.CurrentUserPrincipal;
import com.dailycollection.security.TokenRevocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RequestContext requestContext;
    private final TokenRevocationService tokenRevocationService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success(requestContext.requestId(), "Login successful.", authService.login(request)));
    }

    @PostMapping("/register")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success(requestContext.requestId(), "Registration successful.", authService.register(request)));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
        @RequestHeader("Authorization") String authorization,
        @AuthenticationPrincipal CurrentUserPrincipal principal
    ) {
        tokenRevocationService.revoke(authorization.substring(7));
        authService.recordLogout(principal.getId(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success(requestContext.requestId(), "Logout successful.", null));
    }
}
