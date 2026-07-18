package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.bachat.dto.BachatAccountResponse;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.entity.PaymentMethod;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.customer.dto.CustomerResponse;
import com.dailycollection.customer.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BachatProfileServiceTest {

    @Mock
    private CustomerService customerService;

    @Mock
    private BachatAccountService accountService;

    @Mock
    private BachatCalculationService calculationService;

    @Mock
    private BachatCollectionRepository collectionRepository;

    private BachatProfileService service;

    @BeforeEach
    void setUp() {
        service = new BachatProfileService(
                customerService,
                accountService,
                calculationService,
                collectionRepository
        );
    }

    @Test
    void profileOrchestratesAllSourcesWithoutCalculatingValues() {
        String customerId = "CUS000001";
        UUID accountId = UUID.randomUUID();
        LocalDate asOfDate = LocalDate.of(2026, 7, 2);
        CustomerResponse customer = mock(CustomerResponse.class);
        BachatAccountResponse account = mock(BachatAccountResponse.class);
        when(account.id()).thenReturn(accountId);
        when(customerService.get(customerId)).thenReturn(customer);
        when(accountService.getLatestForCustomer(customerId)).thenReturn(account);
        when(collectionRepository.findTop10ByBachatAccount_IdOrderByCollectionDateDescCreatedAtDesc(accountId))
                .thenReturn(List.of(collection()));
        when(calculationService.calculateCurrentSavings(accountId, asOfDate))
                .thenReturn(new BigDecimal("1000.00"));
        when(calculationService.calculatePendingAmount(accountId, asOfDate))
                .thenReturn(new BigDecimal("200.00"));
        when(calculationService.calculateMissedMonths(accountId, asOfDate)).thenReturn(1L);
        when(calculationService.calculatePenalty(accountId, asOfDate))
                .thenReturn(new BigDecimal("60.00"));
        when(calculationService.calculateInterest(accountId, asOfDate))
                .thenReturn(new BigDecimal("6.00"));
        when(calculationService.calculateReward(accountId, asOfDate))
                .thenReturn(new BigDecimal("0.00"));
        when(calculationService.calculateSettlement(accountId, asOfDate))
                .thenReturn(new BigDecimal("946.00"));

        var response = service.getProfile(customerId, asOfDate);

        assertEquals(customer, response.customer());
        assertEquals(account, response.account());
        assertEquals(new BigDecimal("1000.00"), response.currentSavings());
        assertEquals(1, response.recentCollections().size());
        verify(calculationService).calculateCurrentSavings(accountId, asOfDate);
        verify(calculationService).calculatePendingAmount(accountId, asOfDate);
        verify(calculationService).calculateMissedMonths(accountId, asOfDate);
        verify(calculationService).calculatePenalty(accountId, asOfDate);
        verify(calculationService).calculateInterest(accountId, asOfDate);
        verify(calculationService).calculateReward(accountId, asOfDate);
        verify(calculationService).calculateSettlement(accountId, asOfDate);
    }

    private BachatCollection collection() {
        AppUser collector = new AppUser();
        collector.setId(UUID.randomUUID());
        collector.setUsername("collector");

        BachatCollection collection = new BachatCollection();
        collection.setId(UUID.randomUUID());
        collection.setCollectionDate(LocalDate.of(2026, 7, 1));
        collection.setCollectionAmount(new BigDecimal("100.00"));
        collection.setPaymentMethod(PaymentMethod.CASH);
        collection.setCollector(collector);
        collection.setCreatedAt(Instant.parse("2026-07-01T10:00:00Z"));
        return collection;
    }
}
