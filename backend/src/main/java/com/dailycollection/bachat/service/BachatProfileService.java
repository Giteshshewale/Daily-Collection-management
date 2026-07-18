package com.dailycollection.bachat.service;

import com.dailycollection.bachat.dto.BachatAccountResponse;
import com.dailycollection.bachat.dto.BachatProfileResponse;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.customer.dto.CustomerResponse;
import com.dailycollection.customer.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BachatProfileService {

    private final CustomerService customerService;
    private final BachatAccountService accountService;
    private final BachatCalculationService calculationService;
    private final BachatCollectionRepository collectionRepository;

    public BachatProfileResponse getProfile(String customerId, LocalDate asOfDate) {
        LocalDate effectiveDate = asOfDate == null ? LocalDate.now() : asOfDate;
        CustomerResponse customer = customerService.get(customerId);
        BachatAccountResponse account = accountService.getLatestForCustomer(customerId);

        List<BachatProfileResponse.RecentCollection> recentCollections = collectionRepository
                .findTop10ByBachatAccount_IdOrderByCollectionDateDescCreatedAtDesc(account.id())
                .stream()
                .map(this::toRecentCollection)
                .toList();

        return new BachatProfileResponse(
                customer,
                account,
                effectiveDate,
                calculationService.calculateCurrentSavings(account.id(), effectiveDate),
                calculationService.calculatePendingAmount(account.id(), effectiveDate),
                calculationService.calculateMissedMonths(account.id(), effectiveDate),
                calculationService.calculatePenalty(account.id(), effectiveDate),
                calculationService.calculateInterest(account.id(), effectiveDate),
                calculationService.calculateReward(account.id(), effectiveDate),
                calculationService.calculateSettlement(account.id(), effectiveDate),
                recentCollections
        );
    }

    private BachatProfileResponse.RecentCollection toRecentCollection(BachatCollection collection) {
        return new BachatProfileResponse.RecentCollection(
                collection.getId(),
                collection.getCollectionDate(),
                collection.getCollectionAmount(),
                collection.getPaymentMethod(),
                collection.getTransactionReference(),
                collection.getCollector().getId(),
                collection.getCollector().getUsername(),
                collection.getRemarks(),
                collection.getCreatedAt()
        );
    }
}
