package com.dailycollection.bachat.controller;

import com.dailycollection.bachat.dto.BachatProfileResponse;
import com.dailycollection.bachat.service.BachatProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/bachat/profile")
@RequiredArgsConstructor
public class BachatProfileController {

    private final BachatProfileService profileService;

    @GetMapping("/{customerId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'COLLECTOR')")
    public BachatProfileResponse getProfile(
            @PathVariable String customerId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate
    ) {
        return profileService.getProfile(customerId, asOfDate);
    }
}
