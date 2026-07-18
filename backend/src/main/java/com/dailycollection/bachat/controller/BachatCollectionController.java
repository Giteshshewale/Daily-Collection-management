package com.dailycollection.bachat.controller;

import com.dailycollection.bachat.dto.BachatCollectionResponse;
import com.dailycollection.bachat.dto.CreateBachatCollectionRequest;
import com.dailycollection.bachat.service.BachatCollectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/bachat")
@RequiredArgsConstructor
public class BachatCollectionController {

    private final BachatCollectionService collectionService;

    @PostMapping("/collections")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public BachatCollectionResponse create(
            @Valid @RequestBody CreateBachatCollectionRequest request,
            Authentication authentication
    ) {
        return collectionService.create(request, authentication.getName());
    }

    @GetMapping("/collections/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public BachatCollectionResponse get(@PathVariable UUID id) {
        return collectionService.get(id);
    }

    @GetMapping("/collections")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public Page<BachatCollectionResponse> list(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) Long collectorId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction
    ) {
        return collectionService.list(
                query,
                accountId,
                collectorId,
                dateFrom,
                dateTo,
                page,
                size,
                sortBy,
                direction
        );
    }

    @GetMapping("/accounts/{id}/collections")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public Page<BachatCollectionResponse> listForAccount(
            @PathVariable UUID id,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction
    ) {
        return collectionService.listForAccount(id, dateFrom, dateTo, page, size, sortBy, direction);
    }
}
