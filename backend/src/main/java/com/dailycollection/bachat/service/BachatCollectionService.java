package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.BachatCollectionResponse;
import com.dailycollection.bachat.dto.CreateBachatCollectionRequest;
import com.dailycollection.bachat.entity.BachatAccount;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatCollection;
import com.dailycollection.bachat.repository.BachatAccountRepository;
import com.dailycollection.bachat.repository.BachatCollectionRepository;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.customer.entity.Customer;
import com.dailycollection.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BachatCollectionService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "collectionDate",
            "collectionAmount",
            "paymentMethod",
            "createdAt"
    );

    private final BachatCollectionRepository collectionRepository;
    private final BachatAccountRepository accountRepository;
    private final AppUserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public BachatCollectionResponse create(CreateBachatCollectionRequest request, String username) {
        AppUser creator = requireUserByUsername(username);
        BachatAccount account = accountRepository.findById(request.bachatAccountId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat account not found"));

        if (account.getStatus() != BachatAccountStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Collections can only be recorded for an active account");
        }

        BachatCollection collection = new BachatCollection();
        collection.setBachatAccount(account);
        collection.setCustomer(account.getCustomer());
        collection.setCollectionDate(request.collectionDate());
        collection.setCollectionAmount(request.collectionAmount());
        collection.setPaymentMethod(request.paymentMethod());
        collection.setTransactionReference(normalize(request.transactionReference()));
        collection.setCollector(creator);
        collection.setRemarks(normalize(request.remarks()));
        collection.setCreatedAt(Instant.now());
        collection.setCreatedBy(creator);

        BachatCollection saved = collectionRepository.saveAndFlush(collection);
        auditService.record(creator.getId(), creator.getUsername(), "BACHAT_COLLECTION_CREATED");
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public BachatCollectionResponse get(UUID collectionId) {
        return toResponse(requireCollection(collectionId));
    }

    @Transactional(readOnly = true)
    public Page<BachatCollectionResponse> list(
            String query,
            UUID accountId,
            Long collectorId,
            LocalDate dateFrom,
            LocalDate dateTo,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        validateDateRange(dateFrom, dateTo);
        Pageable pageable = pageable(page, size, sortBy, direction);
        return collectionRepository.findCollections(
                normalizeQuery(query),
                accountId,
                collectorId,
                dateFrom,
                dateTo,
                pageable
        ).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<BachatCollectionResponse> listForAccount(
            UUID accountId,
            LocalDate dateFrom,
            LocalDate dateTo,
            int page,
            int size,
            String sortBy,
            String direction
    ) {
        if (!accountRepository.existsById(accountId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Bachat account not found");
        }
        return list("", accountId, null, dateFrom, dateTo, page, size, sortBy, direction);
    }

    private AppUser requireUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    private BachatCollection requireCollection(UUID collectionId) {
        return collectionRepository.findById(collectionId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat collection not found"));
    }

    private void validateDateRange(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Date from must not be after date to");
        }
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

    private String normalizeQuery(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BachatCollectionResponse toResponse(BachatCollection collection) {
        BachatAccount account = collection.getBachatAccount();
        Customer customer = collection.getCustomer();
        AppUser collector = collection.getCollector();
        return new BachatCollectionResponse(
                collection.getId(),
                account.getId(),
                account.getAccountNumber(),
                customer.getId(),
                customer.getCustomerId(),
                customer.getFullName(),
                collection.getCollectionDate(),
                collection.getCollectionAmount(),
                collection.getPaymentMethod(),
                collection.getTransactionReference(),
                collector.getId(),
                collector.getUsername(),
                collection.getRemarks(),
                collection.getCreatedAt(),
                collection.getCreatedBy().getId()
        );
    }
}
