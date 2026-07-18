package com.dailycollection.customer.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.customer.dto.CreateCustomerRequest;
import com.dailycollection.customer.dto.CustomerResponse;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.entity.CustomerStatus;
import com.dailycollection.customer.repository.CustomerRepository;
import com.dailycollection.exception.ConflictException;
import com.dailycollection.security.CurrentUserPrincipal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AuditService auditService;

    private CustomerService customerService;
    private CurrentUserPrincipal admin;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, auditService);
        AppUser user = new AppUser();
        user.setId(1L);
        user.setUsername("admin");
        user.setEmail("admin@example.test");
        user.setPasswordHash("not-used");
        user.setFullName("Admin");
        user.setRole(UserRole.ADMIN);
        user.setStatus(UserStatus.ACTIVE);
        admin = new CurrentUserPrincipal(user);
    }

    @Test
    void createsCustomerWithGeneratedBusinessId() {
        when(customerRepository.existsByMobile("9876543210")).thenReturn(false);
        when(customerRepository.nextCustomerNumber()).thenReturn(1L);
        when(customerRepository.saveAndFlush(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(UUID.randomUUID());
            customer.setCreatedAt(Instant.now());
            customer.setUpdatedAt(Instant.now());
            return customer;
        });

        CustomerResponse response = customerService.create(validRequest(), admin);

        assertThat(response.customerId()).isEqualTo("SBG0001");
        assertThat(response.status()).isEqualTo(CustomerStatus.ACTIVE);
        verify(auditService).record(
            admin.getId(),
            admin.getUsername(),
            "CUSTOMER_CREATED SBG0001"
        );
    }

    @Test
    void rejectsDuplicatePrimaryMobile() {
        when(customerRepository.existsByMobile("9876543210")).thenReturn(true);

        assertThatThrownBy(() -> customerService.create(validRequest(), admin))
            .isInstanceOf(ConflictException.class)
            .hasMessage("A customer with this mobile number already exists.");
    }

    @Test
    void softDeleteMarksCustomerInactive() {
        Customer customer = new Customer();
        customer.setId(UUID.randomUUID());
        customer.setCustomerId("SBG0001");
        customer.setStatus(CustomerStatus.ACTIVE);
        when(customerRepository.findByCustomerIdIgnoreCase("SBG0001"))
            .thenReturn(Optional.of(customer));
        when(customerRepository.saveAndFlush(customer)).thenReturn(customer);

        CustomerResponse response = customerService.softDelete("SBG0001", admin);

        assertThat(response.status()).isEqualTo(CustomerStatus.INACTIVE);
        verify(customerRepository).saveAndFlush(customer);
    }

    private CreateCustomerRequest validRequest() {
        return new CreateCustomerRequest(
            "Sample Customer",
            "Sample Shop",
            "Sample Customer",
            "9876543210",
            "",
            "Sample Address",
            "",
            "",
            "",
            "Created for test"
        );
    }
}
