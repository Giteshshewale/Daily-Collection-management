package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.CreateBachatAccountRequest;
import com.dailycollection.bachat.dto.UpdateBachatAccountRequest;
import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.entity.CustomerStatus;
import com.dailycollection.customer.repository.CustomerRepository;
import com.dailycollection.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BachatAccountServiceTest {

    @Mock
    private BachatAccountRepository accountRepository;

    @Mock
    private BachatCollectionRepository collectionRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private AppUserRepository userRepository;

    @Mock
    private AuditService auditService;

    private BachatAccountService service;
    private Customer customer;
    private AppUser actor;

    @BeforeEach
    void setUp() {
        service = new BachatAccountService(
                accountRepository,
                collectionRepository,
                customerRepository,
                userRepository,
                auditService
        );

        customer = new Customer();
        customer.setId(UUID.randomUUID());
        customer.setCustomerId("CUS000001");
        customer.setFullName("Test Customer");
        customer.setStatus(CustomerStatus.ACTIVE);

        actor = new AppUser();
        actor.setId(UUID.randomUUID());
        actor.setUsername("admin");
    }

    @Test
    void createCalculatesExpectedEndDateAndGeneratesAccountNumber() {
        CreateBachatAccountRequest request = request();
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(customerRepository.findByCustomerIdIgnoreCase("CUS000001")).thenReturn(Optional.of(customer));
        when(accountRepository.existsByCustomer_IdAndStatus(customer.getId(), BachatAccountStatus.ACTIVE))
                .thenReturn(false);
        when(accountRepository.existsByCustomer_IdAndStatus(
                customer.getId(),
                BachatAccountStatus.PERMANENTLY_CLOSED
        )).thenReturn(false);
        when(accountRepository.nextAccountNumber()).thenReturn(1L);
        when(accountRepository.saveAndFlush(any(BachatAccount.class))).thenAnswer(invocation -> {
            BachatAccount account = invocation.getArgument(0);
            account.setId(UUID.randomUUID());
            return account;
        });

        var response = service.create(request, "admin");

        assertEquals("BCH000001", response.accountNumber());
        assertEquals(LocalDate.of(2031, 1, 1), response.expectedEndDate());
        assertEquals(BachatAccountStatus.ACTIVE, response.status());
        verify(auditService).record(actor.getId(), "admin", "BACHAT_ACCOUNT_CREATED");
    }

    @Test
    void createRejectsCustomerWithActiveAccount() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(customerRepository.findByCustomerIdIgnoreCase("CUS000001")).thenReturn(Optional.of(customer));
        when(accountRepository.existsByCustomer_IdAndStatus(customer.getId(), BachatAccountStatus.ACTIVE))
                .thenReturn(true);

        assertThrows(ApiException.class, () -> service.create(request(), "admin"));

        verify(accountRepository, never()).saveAndFlush(any(BachatAccount.class));
    }

    @Test
    void createRejectsReEnrollmentAfterPermanentClosure() {
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(customerRepository.findByCustomerIdIgnoreCase("CUS000001")).thenReturn(Optional.of(customer));
        when(accountRepository.existsByCustomer_IdAndStatus(customer.getId(), BachatAccountStatus.ACTIVE))
                .thenReturn(false);
        when(accountRepository.existsByCustomer_IdAndStatus(
                customer.getId(),
                BachatAccountStatus.PERMANENTLY_CLOSED
        )).thenReturn(true);

        assertThrows(ApiException.class, () -> service.create(request(), "admin"));

        verify(accountRepository, never()).saveAndFlush(any(BachatAccount.class));
    }

    @Test
    void activateRejectsWhenAnotherAccountIsActive() {
        BachatAccount account = existingAccount(BachatAccountStatus.SUSPENDED);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(accountRepository.existsByCustomer_IdAndStatusAndIdNot(
                customer.getId(),
                BachatAccountStatus.ACTIVE,
                account.getId()
        )).thenReturn(true);

        assertThrows(ApiException.class, () -> service.activate(account.getId(), "admin"));

        verify(accountRepository, never()).saveAndFlush(any(BachatAccount.class));
    }

    @Test
    void permanentlyClosedAccountCannotBeUpdated() {
        BachatAccount account = existingAccount(BachatAccountStatus.PERMANENTLY_CLOSED);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));

        assertThrows(
                ApiException.class,
                () -> service.suspend(account.getId(), "admin")
        );

        verify(accountRepository, never()).saveAndFlush(any(BachatAccount.class));
    }

    @Test
    void updateRejectsFinancialChangesAfterFirstCollection() {
        BachatAccount account = existingAccount(BachatAccountStatus.ACTIVE);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(collectionRepository.existsByBachatAccount_Id(account.getId())).thenReturn(true);

        UpdateBachatAccountRequest request = new UpdateBachatAccountRequest(
                new BigDecimal("200.00"),
                null,
                null,
                null,
                null,
                null,
                "Changed terms"
        );

        assertThrows(ApiException.class, () -> service.update(account.getId(), request, "admin"));

        verify(accountRepository, never()).saveAndFlush(any(BachatAccount.class));
    }

    @Test
    void updateAllowsRemarksOnlyAfterFirstCollection() {
        BachatAccount account = existingAccount(BachatAccountStatus.ACTIVE);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(collectionRepository.existsByBachatAccount_Id(account.getId())).thenReturn(true);
        when(accountRepository.saveAndFlush(account)).thenReturn(account);

        UpdateBachatAccountRequest request = new UpdateBachatAccountRequest(
                null,
                null,
                null,
                null,
                null,
                null,
                "Updated remarks"
        );

        var response = service.update(account.getId(), request, "admin");

        assertEquals("Updated remarks", response.remarks());
        assertEquals(new BigDecimal("100.00"), response.dailyAmount());
        verify(auditService).record(actor.getId(), "admin", "BACHAT_ACCOUNT_UPDATED");
    }

    private CreateBachatAccountRequest request() {
        return new CreateBachatAccountRequest(
                "CUS000001",
                new BigDecimal("100.00"),
                LocalDate.of(2026, 1, 1),
                60,
                new BigDecimal("60000.00"),
                24,
                new BigDecimal("0.6000"),
                "Initial enrollment"
        );
    }

    private BachatAccount existingAccount(BachatAccountStatus status) {
        BachatAccount account = new BachatAccount();
        account.setId(UUID.randomUUID());
        account.setCustomer(customer);
        account.setAccountNumber("BCH000001");
        account.setDailyAmount(new BigDecimal("100.00"));
        account.setStartDate(LocalDate.of(2026, 1, 1));
        account.setExpectedEndDate(LocalDate.of(2031, 1, 1));
        account.setDurationMonths(60);
        account.setConfiguredRewardAmount(new BigDecimal("60000.00"));
        account.setInterestEligibilityMonths(24);
        account.setInterestPercentage(new BigDecimal("0.6000"));
        account.setStatus(status);
        account.setCreatedBy(actor);
        account.setUpdatedBy(actor);
        return account;
    }
}
