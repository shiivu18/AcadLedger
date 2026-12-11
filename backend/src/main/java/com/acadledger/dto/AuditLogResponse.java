package com.acadledger.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String correlationId,
        String actorEmail,
        String actorRole,
        String action,
        String entityType,
        String entityId,
        String beforeState,
        String afterState,
        Instant createdAt
) {}
