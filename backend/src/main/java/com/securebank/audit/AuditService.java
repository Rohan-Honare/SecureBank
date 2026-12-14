package com.securebank.audit;

import com.securebank.entity.AuditLog;
import com.securebank.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Callers must never put passwords, tokens or full account details into {@code details}. */
@Service
public class AuditService {
    private final AuditLogRepository logs;

    public AuditService(AuditLogRepository logs) {
        this.logs = logs;
    }

    /** Joins the caller's transaction, so the record exists only if the action committed. */
    @Transactional
    public void record(Long userId, String action, String entityType, Long entityId, Map<String, Object> details) {
        save(userId, action, entityType, entityId, details);
    }

    /** Survives a rollback of the caller; used for rejected requests. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long userId, String action, String entityType, Map<String, Object> details) {
        save(userId, action, entityType, null, details);
    }

    private void save(Long userId, String action, String entityType, Long entityId, Map<String, Object> details) {
        AuditLog entry = new AuditLog();
        entry.setUserId(userId);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details);
        logs.save(entry);
    }
}
