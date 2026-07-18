package com.dailycollection.bachat.service;

import com.dailycollection.bachat.dto.BachatDashboardResponse;
import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.customer.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BachatDashboardService {

    private static final int READ_PAGE_SIZE = 200;
    private static final int RECENT_COLLECTION_LIMIT = 10;
    private static final int TOP_PENDING_LIMIT = 10;

    private final BachatCalculationService calculationService;
    private final BachatCollectionRepository collectionRepository;
    private final BachatAccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    public BachatDashboardResponse getDashboard(LocalDate asOfDate) {
        LocalDate effectiveDate = asOfDate == null ? LocalDate.now() : asOfDate;
        List<BachatAccount> activeAccounts = loadAccounts(BachatAccountStatus.ACTIVE);
        long closedAccounts = accountRepository.findAccounts(
                BachatAccountStatus.PERMANENTLY_CLOSED,
                PageRequest.of(0, 1)
        ).getTotalElements();

        BigDecimal totalSavings = zero();
        BigDecimal totalPending = zero();
        BigDecimal totalPenalty = zero();
        BigDecimal totalInterest = zero();
        BigDecimal totalReward = zero();
        long totalMissedMonths = 0;
        long pendingCustomers = 0;
        List<PendingAccount> pendingAccounts = new ArrayList<>();

        for (BachatAccount account : activeAccounts) {
            UUID accountId = account.getId();
            BigDecimal savings = calculationService.calculateCurrentSavings(accountId, effectiveDate);
            BigDecimal pending = calculationService.calculatePendingAmount(accountId, effectiveDate);
            long missedMonths = calculationService.calculateMissedMonths(accountId, effectiveDate);

            totalSavings = totalSavings.add(savings);
            totalPending = totalPending.add(pending);
            totalPenalty = totalPenalty.add(
                    calculationService.calculatePenalty(accountId, effectiveDate)
            );
            totalMissedMonths = Math.addExact(totalMissedMonths, missedMonths);
            totalInterest = totalInterest.add(
                    calculationService.calculateInterest(accountId, effectiveDate)
            );
            totalReward = totalReward.add(
                    calculationService.calculateReward(accountId, effectiveDate)
            );

            if (pending.signum() > 0) {
                pendingCustomers++;
                pendingAccounts.add(new PendingAccount(account, pending, missedMonths));
            }
        }

        return new BachatDashboardResponse(
                effectiveDate,
                activeAccounts.size(),
                closedAccounts,
                money(totalSavings),
                money(todayCollections(effectiveDate)),
                money(totalPending),
                money(totalPenalty),
                totalMissedMonths,
                money(totalInterest),
                money(totalReward),
                pendingCustomers,
                recentCollections(effectiveDate),
                topPendingCustomers(pendingAccounts)
        );
    }

    private List<BachatAccount> loadAccounts(BachatAccountStatus status) {
        List<BachatAccount> accounts = new ArrayList<>();
        int pageNumber = 0;
        Page<BachatAccount> page;
        do {
            page = accountRepository.findAccounts(
                    status,
                    PageRequest.of(
                            pageNumber++,
                            READ_PAGE_SIZE,
                            Sort.by(Sort.Direction.ASC, "createdAt")
                    )
            );
            accounts.addAll(page.getContent());
        } while (page.hasNext());
        return accounts;
    }

    private BigDecimal todayCollections(LocalDate asOfDate) {
        BigDecimal total = zero();
        int pageNumber = 0;
        Page<BachatCollection> page;
        do {
            page = collectionRepository.findCollections(
                    "",
                    null,
                    null,
                    asOfDate,
                    asOfDate,
                    PageRequest.of(
                            pageNumber++,
                            READ_PAGE_SIZE,
                            Sort.by(Sort.Direction.ASC, "createdAt")
                    )
            );
            total = page.getContent().stream()
                    .map(BachatCollection::getCollectionAmount)
                    .reduce(total, BigDecimal::add);
        } while (page.hasNext());
        return total;
    }

    private List<BachatDashboardResponse.RecentCollection> recentCollections(LocalDate asOfDate) {
        return collectionRepository.findCollections(
                        "",
                        null,
                        null,
                        null,
                        asOfDate,
                        PageRequest.of(
                                0,
                                RECENT_COLLECTION_LIMIT,
                                Sort.by(Sort.Direction.DESC, "createdAt")
                        )
                )
                .getContent()
                .stream()
                .map(this::toRecentCollection)
                .toList();
    }

    private List<BachatDashboardResponse.TopPendingCustomer> topPendingCustomers(
            List<PendingAccount> pendingAccounts
    ) {
        return pendingAccounts.stream()
                .sorted(Comparator.comparing(PendingAccount::pending).reversed())
                .limit(TOP_PENDING_LIMIT)
                .map(this::toTopPendingCustomer)
                .toList();
    }

    private BachatDashboardResponse.TopPendingCustomer toTopPendingCustomer(
            PendingAccount pendingAccount
    ) {
        BachatAccount account = pendingAccount.account();
        Customer customer = customerRepository.findById(account.getCustomer().getId())
                .orElse(account.getCustomer());
        return new BachatDashboardResponse.TopPendingCustomer(
                customer.getId(),
                customer.getCustomerId(),
                customer.getFullName(),
                account.getId(),
                account.getAccountNumber(),
                money(pendingAccount.pending()),
                pendingAccount.missedMonths()
        );
    }

    private BachatDashboardResponse.RecentCollection toRecentCollection(BachatCollection collection) {
        return new BachatDashboardResponse.RecentCollection(
                collection.getId(),
                collection.getBachatAccount().getId(),
                collection.getBachatAccount().getAccountNumber(),
                collection.getCustomer().getCustomerId(),
                collection.getCustomer().getFullName(),
                collection.getCollectionDate(),
                collection.getCollectionAmount(),
                collection.getPaymentMethod(),
                collection.getCollector().getId(),
                collection.getCollector().getUsername(),
                collection.getCreatedAt()
        );
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
    }

    private record PendingAccount(
            BachatAccount account,
            BigDecimal pending,
            long missedMonths
    ) {
    }
}
