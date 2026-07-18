package com.dailycollection.security;

import com.dailycollection.auth.entity.UserRole;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AuthorizationSupport {

    public boolean isAdmin(CurrentUserPrincipal principal) {
        return principal != null && principal.getRole() == UserRole.ADMIN;
    }

    public boolean isCollector(CurrentUserPrincipal principal) {
        return principal != null && principal.getRole() == UserRole.COLLECTOR;
    }

    public boolean canAccessCollectorScopedRecord(CurrentUserPrincipal principal, UUID collectorId) {
        if (isAdmin(principal)) {
            return true;
        }
        return isCollector(principal) && principal.getId().equals(collectorId);
    }
}
