package com.dailycollection.bachat.controller;

import com.dailycollection.bachat.dto.BachatClosureResponse;
import com.dailycollection.bachat.dto.CreateBachatClosureRequest;
import com.dailycollection.bachat.service.BachatClosureService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/bachat/closure")
@RequiredArgsConstructor
public class BachatClosureController {

    private final BachatClosureService closureService;

    @PostMapping("/{accountId}")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public BachatClosureResponse close(
            @PathVariable UUID accountId,
            @Valid @RequestBody(required = false) CreateBachatClosureRequest request,
            Authentication authentication
    ) {
        CreateBachatClosureRequest effectiveRequest =
                request == null ? new CreateBachatClosureRequest(null) : request;
        return closureService.close(accountId, effectiveRequest, authentication.getName());
    }

    @GetMapping("/{accountId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public BachatClosureResponse get(@PathVariable UUID accountId) {
        return closureService.getByAccountId(accountId);
    }
}
