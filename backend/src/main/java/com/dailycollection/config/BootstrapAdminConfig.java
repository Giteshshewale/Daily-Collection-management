package com.dailycollection.config;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.entity.CustomerStatus;
import com.dailycollection.customer.repository.CustomerRepository;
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
    private final CustomerRepository customerRepository;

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

            if (customerRepository.count() == 0) {
                AppUser adminUser = userRepository.findByUsername(properties.username() != null ? properties.username() : "admin")
                    .orElse(saved);
                if (adminUser != null) {
                    Customer c1 = new Customer();
                    c1.setCustomerId("SBG" + String.format(java.util.Locale.ROOT, "%04d", customerRepository.nextCustomerNumber()));
                    c1.setFullName("Ramesh Kumar");
                    c1.setShopName("Ramesh Kirana Store");
                    c1.setOwnerName("Ramesh Kumar");
                    c1.setMobile("9876543210");
                    c1.setAddress("Shop No 5, Main Market, Mumbai");
                    c1.setStatus(CustomerStatus.ACTIVE);
                    c1.setCreatedBy(adminUser.getId());
                    customerRepository.save(c1);

                    Customer c2 = new Customer();
                    c2.setCustomerId("SBG" + String.format(java.util.Locale.ROOT, "%04d", customerRepository.nextCustomerNumber()));
                    c2.setFullName("Sunita Sharma");
                    c2.setShopName("Sunita Ladies Boutique");
                    c2.setOwnerName("Sunita Sharma");
                    c2.setMobile("8765432109");
                    c2.setAddress("Plot 12, Sector 4, Vashi, Navi Mumbai");
                    c2.setStatus(CustomerStatus.ACTIVE);
                    c2.setCreatedBy(adminUser.getId());
                    customerRepository.save(c2);
                }
            }
        };
    }
}
