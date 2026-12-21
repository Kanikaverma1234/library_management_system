package com.librarymanagement.audit;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.security.LibraryAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final LibraryAccessService accessService;

    public AuditService(AuditLogRepository repository, LibraryAccessService accessService) {
        this.repository = repository;
        this.accessService = accessService;
    }

    @Transactional
    public void record(
            String entityType,
            UUID entityId,
            UUID libraryId,
            String action,
            String details
    ) {
        repository.save(AuditLog.create(
                currentActorId(),
                libraryId,
                entityType,
                entityId == null ? null : entityId.toString(),
                action,
                details,
                clientIpAddress()
        ));
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<AuditLogResponse> search(
            UUID libraryId,
            String entityType,
            String action,
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    ) {
        if (libraryId == null && !accessService.isSuperAdmin()) {
            throw new ApiException("System-wide audit access requires SUPER_ADMIN.", ErrorCode.FORBIDDEN);
        }
        if (libraryId != null && !accessService.canAccess(libraryId)) {
            throw new ApiException("You cannot access this library's audit logs.", ErrorCode.FORBIDDEN);
        }
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ApiException("The audit date range is invalid.", ErrorCode.VALIDATION_ERROR);
        }
        Page<AuditLog> page = repository.search(
                libraryId, normalize(entityType), normalize(action), from, to, pageable
        );
        return new PaginatedResponse<>(
                page.getContent().stream().map(AuditLogResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private UUID currentActorId() {
        try {
            return accessService.currentUserId();
        } catch (IllegalStateException ex) {
            return null;
        }
    }

    private String clientIpAddress() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String address = request.getRemoteAddr();
        return address == null || address.length() > 64 ? null : address;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
