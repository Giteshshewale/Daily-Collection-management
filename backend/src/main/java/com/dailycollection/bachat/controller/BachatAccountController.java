package com.dailycollection.bachat.controller;

import com.dailycollection.bachat.dto.BachatAccountResponse;
import com.dailycollection.bachat.dto.CreateBachatAccountRequest;
import com.dailycollection.bachat.dto.UpdateBachatAccountRequest;
import com.dailycollection.bachat.entity.BachatAccountStatus;
import com.dailycollection.bachat.service.BachatAccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/bachat/accounts")
@RequiredArgsConstructor
public class BachatAccountController {

    private final BachatAccountService accountService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public BachatAccountResponse create(
            @Valid @RequestBody CreateBachatAccountRequest request,
            Authentication authentication
    ) {
        return accountService.create(request, authentication.getName());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public BachatAccountResponse get(@PathVariable UUID id) {
        return accountService.get(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public Page<BachatAccountResponse> list(
            @RequestParam(required = false) BachatAccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction
    ) {
        return accountService.list(status, page, size, sortBy, direction);
    }

    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public Page<BachatAccountResponse> search(
            @RequestParam(defaultValue = "") String query,
            @RequestParam(required = false) BachatAccountStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction
    ) {
        return accountService.search(query, status, page, size, sortBy, direction);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public BachatAccountResponse update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateBachatAccountRequest request,
            Authentication authentication
    ) {
        return accountService.update(id, request, authentication.getName());
    }

    @PatchMapping("/{id}/suspend")
    @PreAuthorize("hasRole('ADMIN')")
    public BachatAccountResponse suspend(@PathVariable UUID id, Authentication authentication) {
        return accountService.suspend(id, authentication.getName());
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public BachatAccountResponse activate(@PathVariable UUID id, Authentication authentication) {
        return accountService.activate(id, authentication.getName());
    }

}
