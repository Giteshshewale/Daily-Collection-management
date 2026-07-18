package com.dailycollection.bachat.service;

import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BachatCalculationServiceTest {

    @Mock
    private BachatAccountRepository accountRepository;

    @Mock
    private BachatCollectionRepository collectionRepository;

    private BachatCalculationService service;
    private UUID accountId;
    private BachatAccount account;

    @BeforeEach
    void setUp() {
        service = new BachatCalculationService(accountRepository, collectionRepository);
        accountId = UUID.randomUUID();
        account = account();
        when(accountRepository.findById(accountId)).thenReturn(Optional.of(account));
    }

    @Test
    void currentSavingsSumsActualCollections() {
        collections("100.00", "100.00", "50.00", "200.00");

        assertEquals(
                new BigDecimal("450.00"),
                service.calculateCurrentSavings(accountId, LocalDate.of(2026, 1, 10))
        );
    }

    @Test
    void pendingIncludesStartDateAndExcludesToday() {
        collections("150.00");

        assertEquals(
                new BigDecimal("250.00"),
                service.calculatePendingAmount(accountId, LocalDate.of(2026, 1, 5))
        );
    }

    @Test
    void pendingNeverBecomesNegative() {
        collections("1000.00");

        assertEquals(
                new BigDecimal("0.00"),
                service.calculatePendingAmount(accountId, LocalDate.of(2026, 1, 5))
        );
    }

    @Test
    void missedMonthsUsesCompleteThirtyDayExpectedAmounts() {
        collections("100.00");

        assertEquals(
                1L,
                service.calculateMissedMonths(accountId, LocalDate.of(2026, 2, 1))
        );
    }

    @Test
    void penaltyUsesCumulativeProgressiveMultiplier() {
        collections();

        assertEquals(
                new BigDecimal("420.00"),
                service.calculatePenalty(accountId, LocalDate.of(2026, 5, 1))
        );
    }

    @Test
    void interestUsesActualSavingsAfterEligibilityMonths() {
        collections("10000.00");

        assertEquals(
                new BigDecimal("60.00"),
                service.calculateInterest(accountId, LocalDate.of(2028, 1, 1))
        );
    }

    @Test
    void interestIsZeroBeforeEligibilityMonths() {
        collections("10000.00");

        assertEquals(
                new BigDecimal("0.00"),
                service.calculateInterest(accountId, LocalDate.of(2027, 12, 31))
        );
    }

    @Test
    void rewardReturnsConfiguredAmountOnlyWhenDurationAndPaymentAreComplete() {
        collections("180000.00");

        assertEquals(
                new BigDecimal("60000.00"),
                service.calculateReward(accountId, LocalDate.of(2031, 1, 1))
        );
    }

    @Test
    void rewardIsZeroWhenFullExpectedAmountHasNotBeenPaid() {
        collections("179999.99");

        assertEquals(
                new BigDecimal("0.00"),
                service.calculateReward(accountId, LocalDate.of(2031, 1, 1))
        );
    }

    @Test
    void settlementAddsInterestAndRewardWithoutDeductingPending() {
        collections("180000.00");

        assertEquals(
                new BigDecimal("241080.00"),
                service.calculateSettlement(accountId, LocalDate.of(2031, 1, 1))
        );
    }

    private BachatAccount account() {
        BachatAccount value = new BachatAccount();
        value.setId(accountId);
        value.setDailyAmount(new BigDecimal("100.00"));
        value.setStartDate(LocalDate.of(2026, 1, 1));
        value.setExpectedEndDate(LocalDate.of(2031, 1, 1));
        value.setDurationMonths(60);
        value.setConfiguredRewardAmount(new BigDecimal("60000.00"));
        value.setInterestEligibilityMonths(24);
        value.setInterestPercentage(new BigDecimal("0.6000"));
        return value;
    }

    private void collections(String... amounts) {
        List<BachatCollection> values = java.util.Arrays.stream(amounts)
                .map(this::collection)
                .toList();
        when(collectionRepository.findAllByBachatAccount_IdAndCollectionDateLessThanEqual(
                eq(accountId),
                any(LocalDate.class)
        )).thenReturn(values);
    }

    private BachatCollection collection(String amount) {
        BachatCollection value = new BachatCollection();
        value.setCollectionAmount(new BigDecimal(amount));
        return value;
    }
}
