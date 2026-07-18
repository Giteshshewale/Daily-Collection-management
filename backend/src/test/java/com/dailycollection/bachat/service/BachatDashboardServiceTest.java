package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.entity.PaymentMethod;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BachatDashboardServiceTest {

    @Mock
    private BachatCalculationService calculationService;

    @Mock
    private BachatCollectionRepository collectionRepository;

    @Mock
    private BachatAccountRepository accountRepository;

    @Mock
    private CustomerRepository customerRepository;

    private BachatDashboardService service;

    @BeforeEach
    void setUp() {
        service = new BachatDashboardService(
                calculationService,
                collectionRepository,
                accountRepository,
                customerRepository
        );
    }

    @Test
    void dashboardAggregatesCalculationResultsAndRepositoryHistory() {
        LocalDate asOfDate = LocalDate.of(2026, 7, 2);
        Customer customer = customer();
        BachatAccount account = account(customer);
        BachatCollection collection = collection(account, customer);

        when(accountRepository.findAccounts(
                eq(BachatAccountStatus.ACTIVE),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(account)));
        when(accountRepository.findAccounts(
                eq(BachatAccountStatus.PERMANENTLY_CLOSED),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 1), 2));
        when(collectionRepository.findCollections(
                eq(""),
                eq(null),
                eq(null),
                any(),
                eq(asOfDate),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(collection)));
        when(customerRepository.findById(customer.getId())).thenReturn(Optional.of(customer));

        UUID accountId = account.getId();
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

        var response = service.getDashboard(asOfDate);

        assertEquals(1, response.totalActiveAccounts());
        assertEquals(2, response.totalPermanentlyClosedAccounts());
        assertEquals(new BigDecimal("1000.00"), response.totalSavings());
        assertEquals(new BigDecimal("100.00"), response.todayTotalCollections());
        assertEquals(new BigDecimal("200.00"), response.totalPendingAmount());
        assertEquals(new BigDecimal("60.00"), response.totalPenaltyAmount());
        assertEquals(1, response.totalMissedMonths());
        assertEquals(1, response.todayPendingCustomers());
        assertEquals(1, response.recentCollections().size());
        assertEquals(1, response.topPendingCustomers().size());
    }

    private Customer customer() {
        Customer customer = new Customer();
        customer.setId(UUID.randomUUID());
        customer.setCustomerId("CUS000001");
        customer.setFullName("Test Customer");
        return customer;
    }

    private BachatAccount account(Customer customer) {
        BachatAccount account = new BachatAccount();
        account.setId(UUID.randomUUID());
        account.setAccountNumber("BCH000001");
        account.setCustomer(customer);
        account.setStatus(BachatAccountStatus.ACTIVE);
        return account;
    }

    private BachatCollection collection(BachatAccount account, Customer customer) {
        AppUser collector = new AppUser();
        collector.setId(UUID.randomUUID());
        collector.setUsername("collector");

        BachatCollection collection = new BachatCollection();
        collection.setId(UUID.randomUUID());
        collection.setBachatAccount(account);
        collection.setCustomer(customer);
        collection.setCollectionDate(LocalDate.of(2026, 7, 2));
        collection.setCollectionAmount(new BigDecimal("100.00"));
        collection.setPaymentMethod(PaymentMethod.CASH);
        collection.setCollector(collector);
        collection.setCreatedAt(Instant.parse("2026-07-02T10:00:00Z"));
        return collection;
    }
}
