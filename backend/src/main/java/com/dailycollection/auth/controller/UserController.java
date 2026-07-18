package com.dailycollection.auth.controller;

import com.dailycollection.auth.dto.UserResponse;
import com.dailycollection.auth.entity.AppUser;
import com.dailycollection.auth.entity.UserRole;
import com.dailycollection.auth.entity.UserStatus;
import com.dailycollection.auth.repository.AppUserRepository;
import com.dailycollection.common.response.ApiResponse;
import com.dailycollection.util.RequestContext;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final AppUserRepository appUserRepository;
    private final RequestContext requestContext;

    @GetMapping("/collectors")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<UserResponse>> listActiveCollectors() {
        List<UserResponse> collectors = appUserRepository.findAll()
            .stream()
            .filter(user -> user.getRole() == UserRole.COLLECTOR)
            .filter(user -> user.getStatus() == UserStatus.ACTIVE)
            .sorted(Comparator.comparing(AppUser::getFullName, String.CASE_INSENSITIVE_ORDER))
            .map(this::toResponse)
            .toList();

        return ApiResponse.success(requestContext.requestId(), "Active collectors retrieved.", collectors);
    }

    private UserResponse toResponse(AppUser user) {
        return new UserResponse(
            user.getId(),
            user.getUsername(),
            user.getEmail(),
            user.getFullName(),
            user.getRole(),
            user.getStatus()
        );
    }
}
