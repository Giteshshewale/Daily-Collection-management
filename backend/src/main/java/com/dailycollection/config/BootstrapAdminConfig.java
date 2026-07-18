package com.dailycollection.config;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.common.audit.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(BootstrapAdminProperties.class)
public class BootstrapAdminConfig {

    private final BootstrapAdminProperties properties;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Bean
    public ApplicationRunner bootstrapAdminRunner() {
        return args -> {
            AppUser saved = null;
            if (properties.enabled()) {
                if (properties.username() == null || properties.password() == null || properties.email() == null) {
                    throw new IllegalStateException("Bootstrap admin is enabled but username, email, or password is missing.");
                }
                if (!userRepository.existsByUsernameIgnoreCase(properties.username())
                    && !userRepository.existsByEmailIgnoreCase(properties.email())) {
                    AppUser admin = new AppUser();
                    admin.setUsername(properties.username().trim());
                    admin.setEmail(properties.email().trim().toLowerCase());
                    admin.setFullName(properties.fullName() == null || properties.fullName().isBlank()
                        ? "System Admin"
                        : properties.fullName().trim());
                    admin.setPasswordHash(passwordEncoder.encode(properties.password()));
                    admin.setRole(UserRole.ADMIN);
                    admin.setStatus(UserStatus.ACTIVE);
                    saved = userRepository.save(admin);
                    auditService.record(saved, "USER_CREATED");
                }
            }
        };
    }
}
