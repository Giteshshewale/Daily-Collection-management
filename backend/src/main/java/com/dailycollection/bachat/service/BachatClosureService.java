package com.dailycollection.bachat.service;

import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.bachat.dto.BachatAccountResponse;
import com.dailycollection.bachat.dto.BachatClosureResponse;
import com.dailycollection.bachat.dto.CreateBachatClosureRequest;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.entity.BachatClosure;
import com.dailycollection.bachat.repository.BachatClosureRepository;
import com.dailycollection.common.audit.AuditService;
import com.dailycollection.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BachatClosureService {

    private final BachatClosureRepository closureRepository;
    private final BachatAccountService accountService;
    private final BachatCalculationService calculationService;
    private final AppUserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public BachatClosureResponse close(
            UUID accountId,
            CreateBachatClosureRequest request,
            String username
    ) {
        BachatAccountResponse account = accountService.get(accountId);
        if (account.status() != BachatAccountStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an active Bachat account can be closed");
        }
        if (closureRepository.existsByAccountId(accountId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Bachat account is already permanently closed");
        }

        AppUser actor = userRepository.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        LocalDate closureDate = LocalDate.now();

        BigDecimal savings = calculationService.calculateCurrentSavings(accountId, closureDate);
        BigDecimal pending = calculationService.calculatePendingAmount(accountId, closureDate);
        long missedMonths = calculationService.calculateMissedMonths(accountId, closureDate);
        BigDecimal penalty = calculationService.calculatePenalty(accountId, closureDate);
        BigDecimal interest = calculationService.calculateInterest(accountId, closureDate);
        BigDecimal reward = calculationService.calculateReward(accountId, closureDate);
        BigDecimal settlement = calculationService.calculateSettlement(accountId, closureDate);

        accountService.close(accountId, username);

        BachatClosure closure = new BachatClosure();
        closure.setAccountId(accountId);
        closure.setCustomerId(account.customerDatabaseId());
        closure.setClosureDate(closureDate);
        closure.setSavings(savings);
        closure.setPenalty(penalty);
        closure.setInterest(interest);
        closure.setReward(reward);
        closure.setSettlement(settlement);
        closure.setRemarks(normalize(request.remarks()));
        closure.setClosedBy(actor.getId());
        closure.setCreatedAt(Instant.now());

        BachatClosure saved = closureRepository.saveAndFlush(closure);
        auditService.record(actor.getId(), actor.getUsername(), "BACHAT_CLOSURE_CREATED");
        return toResponse(saved, pending, missedMonths);
    }

    @Transactional(readOnly = true)
    public BachatClosureResponse getByAccountId(UUID accountId) {
        BachatClosure closure = closureRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Bachat closure not found"));
        BigDecimal pending = calculationService.calculatePendingAmount(accountId, closure.getClosureDate());
        long missedMonths = calculationService.calculateMissedMonths(accountId, closure.getClosureDate());
        return toResponse(closure, pending, missedMonths);
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private BachatClosureResponse toResponse(
            BachatClosure closure,
            BigDecimal pending,
            long missedMonths
    ) {
        return new BachatClosureResponse(
                closure.getId(),
                closure.getAccountId(),
                closure.getCustomerId(),
                closure.getClosureDate(),
                closure.getSavings(),
                pending,
                missedMonths,
                closure.getPenalty(),
                closure.getInterest(),
                closure.getReward(),
                closure.getSettlement(),
                closure.getRemarks(),
                closure.getClosedBy(),
                closure.getCreatedAt()
        );
    }
}
