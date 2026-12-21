package com.librarymanagement.library;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class LibraryService {

    private final LibraryRepository libraryRepository;
    private final AuditService auditService;

    public LibraryService(LibraryRepository libraryRepository, AuditService auditService) {
        this.libraryRepository = libraryRepository;
        this.auditService = auditService;
    }

    @Transactional
    public LibraryResponse create(LibraryRequest request) {
        String code = request.libraryCode().trim();
        if (libraryRepository.existsByLibraryCodeIgnoreCase(code)) {
            throw new ApiException("Library code is already in use.", ErrorCode.DUPLICATE);
        }
        validateHours(request.openingTime(), request.closingTime());
        String timezone = validateTimezone(
                request.timezone() == null ? "Asia/Kolkata" : request.timezone()
        );
        Library library = libraryRepository.save(Library.create(
                code,
                request.name().trim(),
                normalize(request.address()),
                normalize(request.contactNumber()),
                normalize(request.email()),
                request.openingTime(),
                request.closingTime(),
                timezone
        ));
        auditService.record("LIBRARY", library.getId(), library.getId(), "CREATED", "Library created.");
        return LibraryResponse.from(library);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<LibraryResponse> search(
            String search,
            LibraryStatus status,
            Pageable pageable
    ) {
        String normalizedSearch = normalize(search);
        Page<Library> result;
        if (normalizedSearch == null && status == null) {
            result = libraryRepository.findAll(pageable);
        } else if (normalizedSearch == null) {
            result = libraryRepository.findByStatus(status, pageable);
        } else if (status == null) {
            result = libraryRepository.findByNameContainingIgnoreCaseOrLibraryCodeContainingIgnoreCase(
                    normalizedSearch, normalizedSearch, pageable
            );
        } else {
            result = libraryRepository.findByStatusAndNameContainingIgnoreCaseOrStatusAndLibraryCodeContainingIgnoreCase(
                    status, normalizedSearch, status, normalizedSearch, pageable
            );
        }
        return toPage(result, pageable);
    }

    @Transactional(readOnly = true)
    public PublicLibraryDetailsResponse getPublicDetails() {
        List<Library> activeLibraries = libraryRepository.findAllByStatus(
                LibraryStatus.ACTIVE,
                org.springframework.data.domain.PageRequest.of(0, 2)
        );
        if (activeLibraries.isEmpty()) {
            throw new ApiException("No active library is configured.", ErrorCode.NOT_FOUND);
        }
        if (activeLibraries.size() > 1) {
            throw new ApiException("Multiple active libraries are configured.", ErrorCode.CONFLICT);
        }
        return PublicLibraryDetailsResponse.from(activeLibraries.get(0));
    }

    @Transactional(readOnly = true)
    public LibraryResponse get(UUID id) {
        return LibraryResponse.from(requireLibrary(id));
    }

    @Transactional
    public LibraryResponse update(UUID id, LibraryRequest request) {
        Library library = requireLibrary(id);
        if (!library.getLibraryCode().equalsIgnoreCase(request.libraryCode().trim())) {
            throw new ApiException("Library code cannot be changed after creation.", ErrorCode.BAD_REQUEST);
        }
        validateHours(request.openingTime(), request.closingTime());
        library.update(
                request.name().trim(),
                normalize(request.address()),
                normalize(request.contactNumber()),
                normalize(request.email()),
                request.openingTime(),
                request.closingTime(),
                validateTimezone(request.timezone() == null ? library.getTimezone() : request.timezone())
        );
        auditService.record("LIBRARY", library.getId(), library.getId(), "UPDATED",
                "Library configuration updated.");
        return LibraryResponse.from(library);
    }

    @Transactional
    public LibraryResponse deactivate(UUID id) {
        Library library = requireLibrary(id);
        library.deactivate();
        auditService.record("LIBRARY", library.getId(), library.getId(), "DEACTIVATED", "Library deactivated.");
        return LibraryResponse.from(library);
    }

    public Library requireLibrary(UUID id) {
        return libraryRepository.findById(id)
                .orElseThrow(() -> new ApiException("Library not found.", ErrorCode.NOT_FOUND));
    }

    public Library requireActiveLibrary(UUID id) {
        Library library = requireLibrary(id);
        if (library.getStatus() != LibraryStatus.ACTIVE) {
            throw new ApiException("Library is inactive.", ErrorCode.CONFLICT);
        }
        return library;
    }

    private String validateTimezone(String timezone) {
        try {
            return ZoneId.of(timezone.trim()).getId();
        } catch (DateTimeException ex) {
            throw new ApiException("Timezone must be a valid IANA timezone.", ErrorCode.VALIDATION_ERROR);
        }
    }

    private void validateHours(java.time.LocalTime openingTime, java.time.LocalTime closingTime) {
        if ((openingTime == null) != (closingTime == null)
                || (openingTime != null && !openingTime.isBefore(closingTime))) {
            throw new ApiException(
                    "Opening and closing times must both be provided, with opening before closing.",
                    ErrorCode.VALIDATION_ERROR
            );
        }
    }

    private PaginatedResponse<LibraryResponse> toPage(Page<Library> page, Pageable pageable) {
        return new PaginatedResponse<>(
                page.getContent().stream().map(LibraryResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
