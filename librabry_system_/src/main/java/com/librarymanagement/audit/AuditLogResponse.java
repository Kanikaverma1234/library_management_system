package com.librarymanagement.audit;

import java.time.LocalDateTime;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID actorUserId,
        UUID libraryId,
        String entityType,
        String entityId,
        String action,
        String details,
        String ipAddress,
        LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(), log.getActorUserId(), log.getLibraryId(), log.getEntityType(),
                log.getEntityId(), log.getAction(), log.getDetails(), log.getIpAddress(),
                log.getCreatedAt()
        );
    }
}
