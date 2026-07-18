package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.BachatAccountResponse;
import com.dailycollection.bachat.dto.CreateBachatClosureRequest;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatClosure;
import com.dailycollection.bachat.repository.BachatClosureRepository;
import com.dailycollection.common.audit.AuditService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BachatClosureServiceTest {

    @Mock
    private BachatClosureRepository closureRepository;

    @Mock
    private BachatAccountService accountService;

    @Mock
    private BachatCalculationService calculationService;

    @Mock
    private AppUserRepository userRepository;

    @Mock
    private AuditService auditService;

    private BachatClosureService service;
    private UUID accountId;
    private UUID customerId;
    private AppUser actor;

    @BeforeEach
    void setUp() {
        service = new BachatClosureService(
                closureRepository,
                accountService,
                calculationService,
                userRepository,
                auditService
        );
        accountId = UUID.randomUUID();
        customerId = UUID.randomUUID();
        actor = new AppUser();
        actor.setId(UUID.randomUUID());
        actor.setUsername("admin");
    }

    @Test
    void closeStoresCalculationSnapshotAndClosesAccount() {
        BachatAccountResponse account = mock(BachatAccountResponse.class);
        when(account.status()).thenReturn(BachatAccountStatus.ACTIVE);
        when(account.customerDatabaseId()).thenReturn(customerId);
        when(accountService.get(accountId)).thenReturn(account);
        when(closureRepository.existsByAccountId(accountId)).thenReturn(false);
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(actor));
        when(calculationService.calculateCurrentSavings(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("10000.00"));
        when(calculationService.calculatePendingAmount(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("3000.00"));
        when(calculationService.calculateMissedMonths(eq(accountId), any(LocalDate.class)))
                .thenReturn(1L);
        when(calculationService.calculatePenalty(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("60.00"));
        when(calculationService.calculateInterest(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("60.00"));
        when(calculationService.calculateReward(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("0.00"));
        when(calculationService.calculateSettlement(eq(accountId), any(LocalDate.class)))
                .thenReturn(new BigDecimal("10000.00"));
        when(closureRepository.saveAndFlush(any(BachatClosure.class))).thenAnswer(invocation -> {
            BachatClosure closure = invocation.getArgument(0);
            closure.setId(UUID.randomUUID());
            return closure;
        });

        var response = service.close(
                accountId,
                new CreateBachatClosureRequest("Customer requested closure"),
                "admin"
        );

        assertEquals(new BigDecimal("10000.00"), response.savings());
        assertEquals(new BigDecimal("3000.00"), response.pendingAmount());
        assertEquals(new BigDecimal("10000.00"), response.settlement());
        verify(accountService).close(accountId, "admin");
        verify(auditService).record(actor.getId(), "admin", "BACHAT_CLOSURE_CREATED");
    }

    @Test
    void closeRejectsNonActiveAccountBeforeCalculating() {
        BachatAccountResponse account = mock(BachatAccountResponse.class);
        when(account.status()).thenReturn(BachatAccountStatus.SUSPENDED);
        when(accountService.get(accountId)).thenReturn(account);

        assertThrows(
                ApiException.class,
                () -> service.close(accountId, new CreateBachatClosureRequest(null), "admin")
        );

        verify(calculationService, never()).calculateSettlement(any(), any());
        verify(accountService, never()).close(any(), any());
        verify(closureRepository, never()).saveAndFlush(any(BachatClosure.class));
    }
}
