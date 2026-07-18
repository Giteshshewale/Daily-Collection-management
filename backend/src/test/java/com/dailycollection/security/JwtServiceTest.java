package com.dailycollection.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    @Test
    void createsTokenThatResolvesAuthenticatedUserId() {
        JwtProperties properties = new JwtProperties(
            "daily-collection-test",
            "test-secret-that-is-at-least-thirty-two-characters-long",
            15
        );
        JwtService jwtService = new JwtService(properties);
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setUsername("admin");
        user.setEmail("admin@example.test");
        user.setPasswordHash("not-used");
        user.setFullName("Admin");
        user.setRole(UserRole.ADMIN);
        user.setStatus(UserStatus.ACTIVE);
        String token = jwtService.createAccessToken(new CurrentUserPrincipal(user));

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractUserId(token)).isEqualTo(user.getId());
        JwtService otherIssuer = new JwtService(new JwtProperties(
            "another-issuer",
            "test-secret-that-is-at-least-thirty-two-characters-long",
            15
        ));
        assertThatThrownBy(() -> otherIssuer.extractUserId(token))
            .isInstanceOf(RuntimeException.class);
    }
}
