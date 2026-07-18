package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.BachatAccountResponse;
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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BachatAccountService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "accountNumber",
            "startDate",
            "expectedEndDate",
            "dailyAmount",
            "status",
            "createdAt",
            "updatedAt"
    );

    private final BachatAccountRepository accountRepository;
    private final BachatCollectionRepository collectionRepository;
    private final CustomerRepository customerRepository;
    private final AppUserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public BachatAccountResponse create(CreateBachatAccountRequest request, String username) {
        AppUser actor = requireActor(username);
        Customer customer = customerRepository.findByCustomerIdIgnoreCase(request.customerId().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Customer not found"));

        ensureCustomerActive(customer);
        if (accountRepository.existsByCustomer_IdAndStatus(customer.getId(), BachatAccountStatus.ACTIVE)) {
            throw new ApiException(HttpStatus.CONFLICT, "Customer already has an active Bachat account");
        }
        if (accountRepository.existsByCustomer_IdAndStatus(
                customer.getId(),
                BachatAccountStatus.PERMANENTLY_CLOSED
        )) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Re-enrollment after permanent closure is not available yet"
            );
        }

        Instant now = Instant.now();
        BachatAccount account = new BachatAccount();
        account.setCustomer(customer);
        account.setAccountNumber(generateAccountNumber());
        account.setDailyAmount(request.dailyAmount());
        account.setStartDate(request.startDate());
        account.setDurationMonths(request.durationMonths());
        account.setExpectedEndDate(request.startDate().plusMonths(request.durationMonths()));
        account.setConfiguredRewardAmount(request.configuredRewardAmount());
        account.setInterestEligibilityMonths(request.interestEligibilityMonths());
        account.setInterestPercentage(request.interestPercentage());
        account.setStatus(BachatAccountStatus.ACTIVE);
        account.setRemarks(normalizeRemarks(request.remarks()));
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        account.setCreatedBy(actor);
        account.setUpdatedBy(actor);

        BachatAccount saved = accountRepository.saveAndFlush(account);
        auditService.record(actor.getId(), actor.getUsername(), "BACHAT_ACCOUNT_CREATED");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public BachatAccountResponse get(UUID accountId) {
        return toResponse(requireAccount(accountId));
    }

    @Transactional(readOnly = true)
    public BachatAccountResponse getLatestForCustomer(String customerId) {
        BachatAccount account = accountRepository
                .findFirstByCustomer_CustomerIdIgnoreCaseOrderByCreatedAtDesc(customerId.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat account not found"));
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public Page<BachatAccountResponse> list(
            BachatAccountStatus status,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        Pageable pageable = pageable(page, size, sortBy, direction);
        return accountRepository.findAccounts(status, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<BachatAccountResponse> search(
            String query,
            BachatAccountStatus status,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        String normalizedQuery = query == null ? "" : query.trim();
        Pageable pageable = pageable(page, size, sortBy, direction);
        return accountRepository.searchAccounts(normalizedQuery, status, pageable).map(this::toResponse);
    }

    @Transactional
    public BachatAccountResponse update(
            UUID accountId,
            UpdateBachatAccountRequest request,
            String username
    ) {
        AppUser actor = requireActor(username);
        BachatAccount account = requireAccount(accountId);
        ensureNotPermanentlyClosed(account);

        if (collectionRepository.existsByBachatAccount_Id(accountId)
                && attemptsFinancialChange(account, request)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Financial account terms cannot be changed after the first collection"
            );
        }

        applyFinancialUpdates(account, request);
        account.setRemarks(normalizeRemarks(request.remarks()));
        touch(account, actor);

        BachatAccount saved = accountRepository.saveAndFlush(account);
        auditService.record(actor.getId(), actor.getUsername(), "BACHAT_ACCOUNT_UPDATED");
        return toResponse(saved);
    }

    @Transactional
    public BachatAccountResponse suspend(UUID accountId, String username) {
        AppUser actor = requireActor(username);
        BachatAccount account = requireAccount(accountId);
        ensureNotPermanentlyClosed(account);

        if (account.getStatus() != BachatAccountStatus.SUSPENDED) {
            account.setStatus(BachatAccountStatus.SUSPENDED);
            touch(account, actor);
            accountRepository.saveAndFlush(account);
            auditService.record(actor.getId(), actor.getUsername(), "BACHAT_ACCOUNT_SUSPENDED");
        }
        return toResponse(account);
    }

    @Transactional
    public BachatAccountResponse activate(UUID accountId, String username) {
        AppUser actor = requireActor(username);
        BachatAccount account = requireAccount(accountId);
        ensureNotPermanentlyClosed(account);
        ensureCustomerActive(account.getCustomer());

        if (account.getStatus() != BachatAccountStatus.ACTIVE) {
            if (accountRepository.existsByCustomer_IdAndStatusAndIdNot(
                    account.getCustomer().getId(),
                    BachatAccountStatus.ACTIVE,
                    account.getId()
            )) {
                throw new ApiException(HttpStatus.CONFLICT, "Customer already has another active Bachat account");
            }
            account.setStatus(BachatAccountStatus.ACTIVE);
            touch(account, actor);
            accountRepository.saveAndFlush(account);
            auditService.record(actor.getId(), actor.getUsername(), "BACHAT_ACCOUNT_ACTIVATED");
        }
        return toResponse(account);
    }

    @Transactional
    public BachatAccountResponse close(UUID accountId, String username) {
        AppUser actor = requireActor(username);
        BachatAccount account = requireAccount(accountId);

        if (account.getStatus() != BachatAccountStatus.PERMANENTLY_CLOSED) {
            account.setStatus(BachatAccountStatus.PERMANENTLY_CLOSED);
            touch(account, actor);
            accountRepository.saveAndFlush(account);
            auditService.record(actor.getId(), actor.getUsername(), "BACHAT_ACCOUNT_PERMANENTLY_CLOSED");
        }
        return toResponse(account);
    }

    private AppUser requireActor(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    private BachatAccount requireAccount(UUID accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat account not found"));
    }

    private void ensureCustomerActive(Customer customer) {
        if (customer.getStatus() != CustomerStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Inactive customer cannot use a Bachat account");
        }
    }

    private void ensureNotPermanentlyClosed(BachatAccount account) {
        if (account.getStatus() == BachatAccountStatus.PERMANENTLY_CLOSED) {
            throw new ApiException(HttpStatus.CONFLICT, "Permanently closed account cannot be changed");
        }
    }

    private String generateAccountNumber() {
        return "BCH" + String.format(Locale.ROOT, "%06d", accountRepository.nextAccountNumber());
    }

    private Pageable pageable(int page, int size, String sortBy, String direction) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Page must not be negative");
        }
        if (size < 1 || size > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 100");
        }
        String selectedSort = sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy;
        if (!ALLOWED_SORT_FIELDS.contains(selectedSort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported sort field");
        }
        Sort.Direction selectedDirection;
        try {
            selectedDirection = Sort.Direction.fromString(direction == null ? "DESC" : direction);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Sort direction must be ASC or DESC");
        }
        return PageRequest.of(page, size, Sort.by(selectedDirection, selectedSort));
    }

    private void touch(BachatAccount account, AppUser actor) {
        account.setUpdatedAt(Instant.now());
        account.setUpdatedBy(actor);
    }

    private boolean attemptsFinancialChange(
            BachatAccount account,
            UpdateBachatAccountRequest request
    ) {
        return differs(request.dailyAmount(), account.getDailyAmount())
                || differs(request.startDate(), account.getStartDate())
                || differs(request.durationMonths(), account.getDurationMonths())
                || differs(request.configuredRewardAmount(), account.getConfiguredRewardAmount())
                || differs(request.interestEligibilityMonths(), account.getInterestEligibilityMonths())
                || differs(request.interestPercentage(), account.getInterestPercentage());
    }

    private boolean differs(BigDecimal requested, BigDecimal existing) {
        return requested != null && requested.compareTo(existing) != 0;
    }

    private boolean differs(Object requested, Object existing) {
        return requested != null && !requested.equals(existing);
    }

    private void applyFinancialUpdates(
            BachatAccount account,
            UpdateBachatAccountRequest request
    ) {
        if (request.dailyAmount() != null) {
            account.setDailyAmount(request.dailyAmount());
        }
        if (request.startDate() != null) {
            account.setStartDate(request.startDate());
        }
        if (request.durationMonths() != null) {
            account.setDurationMonths(request.durationMonths());
        }
        if (request.configuredRewardAmount() != null) {
            account.setConfiguredRewardAmount(request.configuredRewardAmount());
        }
        if (request.interestEligibilityMonths() != null) {
            account.setInterestEligibilityMonths(request.interestEligibilityMonths());
        }
        if (request.interestPercentage() != null) {
            account.setInterestPercentage(request.interestPercentage());
        }
        account.setExpectedEndDate(
                account.getStartDate().plusMonths(account.getDurationMonths())
        );
    }

    private String normalizeRemarks(String remarks) {
        return remarks == null || remarks.isBlank() ? null : remarks.trim();
    }

    private BachatAccountResponse toResponse(BachatAccount account) {
        Customer customer = account.getCustomer();
        return new BachatAccountResponse(
                account.getId(),
                account.getAccountNumber(),
                customer.getId(),
                customer.getCustomerId(),
                customer.getFullName(),
                account.getDailyAmount(),
                account.getStartDate(),
                account.getExpectedEndDate(),
                account.getDurationMonths(),
                account.getConfiguredRewardAmount(),
                account.getInterestEligibilityMonths(),
                account.getInterestPercentage(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt(),
                account.getCreatedBy().getId(),
                account.getUpdatedBy().getId(),
                account.getRemarks()
        );
    }
}
