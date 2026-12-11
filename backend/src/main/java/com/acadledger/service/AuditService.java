package com.acadledger.service;

import com.acadledger.config.RequestCorrelationFilter;
import com.acadledger.domain.entity.AuditLog;
import com.acadledger.dto.AuditLogResponse;
import com.acadledger.dto.PageResponse;
import com.acadledger.repository.AuditLogRepository;
import com.acadledger.security.UserPrincipal;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(String action, String entityType, String entityId, String beforeState, String afterState) {
        String actorEmail = "system@acadledger.edu";
        String actorRole = "SYSTEM";

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            actorEmail = principal.getEmail();
            actorRole = principal.getRole().name();
        }

        String correlationId = MDC.get(RequestCorrelationFilter.MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "seed-init";
        }

        auditLogRepository.save(new AuditLog(
                correlationId,
                actorEmail,
                actorRole,
                action,
                entityType,
                entityId,
                beforeState,
                afterState
        ));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String entityType, String action, String actorEmail, Pageable pageable) {
        String normalizedType = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        String normalizedAction = (action == null || action.isBlank()) ? null : action.trim();
        String normalizedActor = (actorEmail == null || actorEmail.isBlank()) ? null : actorEmail.trim();

        Page<AuditLogResponse> mapped = auditLogRepository
                .search(normalizedType, normalizedAction, normalizedActor, pageable)
                .map(a -> new AuditLogResponse(
                        a.getId(),
                        a.getCorrelationId(),
                        a.getActorEmail(),
                        a.getActorRole(),
                        a.getAction(),
                        a.getEntityType(),
                        a.getEntityId(),
                        a.getBeforeState(),
                        a.getAfterState(),
                        a.getCreatedAt()
                ));
        return PageResponse.from(mapped);
    }
}
