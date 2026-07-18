package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.CreateBachatCollectionRequest;
import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.entity.PaymentMethod;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.customer.entity.Customer;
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
class BachatCollectionServiceTest {

    @Mock
    private BachatCollectionRepository collectionRepository;

    @Mock
    private BachatAccountRepository accountRepository;

    @Mock
    private AppUserRepository userRepository;

    @Mock
    private AuditService auditService;

    private BachatCollectionService service;
    private AppUser creator;
    private BachatAccount account;

    @BeforeEach
    void setUp() {
        service = new BachatCollectionService(
                collectionRepository,
                accountRepository,
                userRepository,
                auditService
        );

        creator = user("admin");

        Customer customer = new Customer();
        customer.setId(UUID.randomUUID());
        customer.setCustomerId("CUS000001");
        customer.setFullName("Test Customer");

        account = new BachatAccount();
        account.setId(UUID.randomUUID());
        account.setAccountNumber("BCH000001");
        account.setCustomer(customer);
        account.setDailyAmount(new BigDecimal("100.00"));
        account.setStatus(BachatAccountStatus.ACTIVE);
    }

    @Test
    void createRecordsPartialPaymentExactlyAsReceived() {
        var response = createCollection(new BigDecimal("50.00"));

        assertEquals(new BigDecimal("50.00"), response.collectionAmount());
        assertEquals(creator.getId(), response.collectorId());
        verify(auditService).record(creator.getId(), creator.getUsername(), "BACHAT_COLLECTION_CREATED");
    }

    @Test
    void createRecordsAdvancePaymentWithoutDistribution() {
        var response = createCollection(new BigDecimal("500.00"));

        assertEquals(new BigDecimal("500.00"), response.collectionAmount());
        verify(collectionRepository).saveAndFlush(any(BachatCollection.class));
    }

    @Test
    void createRejectsCollectionForSuspendedAccount() {
        account.setStatus(BachatAccountStatus.SUSPENDED);
        CreateBachatCollectionRequest request = request(new BigDecimal("100.00"));
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(creator));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));

        assertThrows(ApiException.class, () -> service.create(request, "admin"));

        verify(collectionRepository, never()).saveAndFlush(any(BachatCollection.class));
        verify(auditService, never()).record(any(), any(), any());
    }

    private com.dailycollection.bachat.dto.BachatCollectionResponse createCollection(BigDecimal amount) {
        CreateBachatCollectionRequest request = request(amount);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(creator));
        when(accountRepository.findById(account.getId())).thenReturn(Optional.of(account));
        when(collectionRepository.saveAndFlush(any(BachatCollection.class))).thenAnswer(invocation -> {
            BachatCollection collection = invocation.getArgument(0);
            collection.setId(UUID.randomUUID());
            return collection;
        });
        return service.create(request, "admin");
    }

    private CreateBachatCollectionRequest request(BigDecimal amount) {
        return new CreateBachatCollectionRequest(
                account.getId(),
                LocalDate.of(2026, 7, 2),
                amount,
                PaymentMethod.CASH,
                null,
                "Counter collection"
        );
    }

    private AppUser user(String username) {
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        return user;
    }
}
