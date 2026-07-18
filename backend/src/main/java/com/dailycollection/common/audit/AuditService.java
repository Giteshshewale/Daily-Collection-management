package com.dailycollection.common.audit;

import com.dailycollection.auth.entity.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AppUser user, String action) {
        save(user.getId(), user.getUsername(), action);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String username, String action) {
        save(null, username, action);
    }

    @Transactional
    public void record(java.util.UUID userId, String username, String action) {
        save(userId, username, action);
    }

    private void save(java.util.UUID userId, String username, String action) {
        AuditLog auditLog = new AuditLog();
        auditLog.setUserId(userId);
        auditLog.setUsername(username);
        auditLog.setAction(action);
        repository.save(auditLog);
    }
}
