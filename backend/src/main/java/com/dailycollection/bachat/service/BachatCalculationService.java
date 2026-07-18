package com.dailycollection.bachat.service;

import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BachatCalculationService {

    private static final BigDecimal DAYS_PER_MONTH = BigDecimal.valueOf(30);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal PENALTY_PERCENTAGE = new BigDecimal("2.00");
    private static final int MONEY_SCALE = 2;

    private final BachatAccountRepository accountRepository;
    private final BachatCollectionRepository collectionRepository;

    public BigDecimal calculateCurrentSavings(UUID accountId, LocalDate asOfDate) {
        return context(accountId, asOfDate).savings();
    }

    public BigDecimal calculatePendingAmount(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        return pending(context);
    }

    public long calculateMissedMonths(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        return missedMonths(context, pending(context));
    }

    public BigDecimal calculatePenalty(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        long missedMonths = missedMonths(context, pending(context));
        if (missedMonths == 0) {
            return zero();
        }

        BigDecimal monthlyPenalty = monthlyExpected(context.account())
                .multiply(PENALTY_PERCENTAGE)
                .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
        long cumulativeMultiplier = 1L + Math.multiplyExact(missedMonths, missedMonths - 1L) / 2L;
        return money(monthlyPenalty.multiply(BigDecimal.valueOf(cumulativeMultiplier)));
    }

    public BigDecimal calculateInterest(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        long completedMonths = completedMonths(context.account().getStartDate(), context.asOfDate());
        if (completedMonths < context.account().getInterestEligibilityMonths()) {
            return zero();
        }
        return money(
                context.savings()
                        .multiply(context.account().getInterestPercentage())
                        .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP)
        );
    }

    public BigDecimal calculateReward(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        boolean durationCompleted = !context.asOfDate().isBefore(context.account().getExpectedEndDate());
        boolean fullyPaid = context.savings().compareTo(fullPlanExpected(context.account())) >= 0;
        return durationCompleted && fullyPaid
                ? money(context.account().getConfiguredRewardAmount())
                : zero();
    }

    public BigDecimal calculateSettlement(UUID accountId, LocalDate asOfDate) {
        CalculationContext context = context(accountId, asOfDate);
        BigDecimal interest = interest(context);
        BigDecimal reward = reward(context);
        BigDecimal penalty = penalty(context);
        return money(context.savings().add(interest).add(reward).subtract(penalty).max(BigDecimal.ZERO));
    }

    private CalculationContext context(UUID accountId, LocalDate requestedDate) {
        LocalDate effectiveDate = requestedDate == null ? LocalDate.now() : requestedDate;
        BachatAccount account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat account not found"));
        List<BachatCollection> collections =
                collectionRepository.findAllByBachatAccount_IdAndCollectionDateLessThanEqual(
                        accountId,
                        effectiveDate
                );
        BigDecimal savings = collections.stream()
                .map(BachatCollection::getCollectionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CalculationContext(account, effectiveDate, money(savings));
    }

    private BigDecimal pending(CalculationContext context) {
        LocalDate expectedThrough = context.asOfDate()
                .minusDays(1)
                .isBefore(context.account().getExpectedEndDate())
                ? context.asOfDate().minusDays(1)
                : context.account().getExpectedEndDate();

        if (expectedThrough.isBefore(context.account().getStartDate())) {
            return zero();
        }

        long expectedDays = ChronoUnit.DAYS.between(
                context.account().getStartDate(),
                expectedThrough
        ) + 1L;
        BigDecimal expectedAmount = context.account().getDailyAmount()
                .multiply(BigDecimal.valueOf(expectedDays));
        return money(expectedAmount.subtract(context.savings()).max(BigDecimal.ZERO));
    }

    private long missedMonths(CalculationContext context, BigDecimal pending) {
        BigDecimal monthlyExpected = monthlyExpected(context.account());
        return pending.divide(monthlyExpected, 0, RoundingMode.FLOOR).longValueExact();
    }

    private BigDecimal penalty(CalculationContext context) {
        long missedMonths = missedMonths(context, pending(context));
        if (missedMonths == 0) {
            return zero();
        }
        BigDecimal monthlyPenalty = monthlyExpected(context.account())
                .multiply(PENALTY_PERCENTAGE)
                .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
        long cumulativeMultiplier = 1L + Math.multiplyExact(missedMonths, missedMonths - 1L) / 2L;
        return money(monthlyPenalty.multiply(BigDecimal.valueOf(cumulativeMultiplier)));
    }

    private BigDecimal interest(CalculationContext context) {
        if (completedMonths(context.account().getStartDate(), context.asOfDate())
                < context.account().getInterestEligibilityMonths()) {
            return zero();
        }
        return money(
                context.savings()
                        .multiply(context.account().getInterestPercentage())
                        .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP)
        );
    }

    private BigDecimal reward(CalculationContext context) {
        boolean durationCompleted = !context.asOfDate().isBefore(context.account().getExpectedEndDate());
        boolean fullyPaid = context.savings().compareTo(fullPlanExpected(context.account())) >= 0;
        return durationCompleted && fullyPaid
                ? money(context.account().getConfiguredRewardAmount())
                : zero();
    }

    private BigDecimal monthlyExpected(BachatAccount account) {
        return money(account.getDailyAmount().multiply(DAYS_PER_MONTH));
    }

    private BigDecimal fullPlanExpected(BachatAccount account) {
        return money(
                account.getDailyAmount()
                        .multiply(DAYS_PER_MONTH)
                        .multiply(BigDecimal.valueOf(account.getDurationMonths()))
        );
    }

    private long completedMonths(LocalDate startDate, LocalDate asOfDate) {
        if (asOfDate.isBefore(startDate)) {
            return 0;
        }
        return ChronoUnit.MONTHS.between(startDate, asOfDate);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.UNNECESSARY);
    }

    private record CalculationContext(
            BachatAccount account,
            LocalDate asOfDate,
            BigDecimal savings
    ) {
    }
}
