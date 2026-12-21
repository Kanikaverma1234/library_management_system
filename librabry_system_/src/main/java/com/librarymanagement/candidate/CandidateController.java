package com.librarymanagement.candidate;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
public class CandidateController {

    private final CandidateService candidateService;

    public CandidateController(CandidateService candidateService) {
        this.candidateService = candidateService;
    }

    @PostMapping("/api/libraries/{libraryId}/candidates")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> register(
            @PathVariable UUID libraryId,
            @Valid @RequestBody CandidateRegistrationRequest request
    ) {
        return ApiResponse.success(
                "Candidate registered successfully.",
                candidateService.register(libraryId, request)
        );
    }

    @GetMapping("/api/libraries/{libraryId}/candidates")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaginatedResponse<CandidateResponse>> search(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) CandidateStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.ASC, "fullName")
        );
        return ApiResponse.success(candidateService.search(libraryId, status, q, pageable));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> get(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(candidateService.get(libraryId, candidateId));
    }

    @PutMapping("/api/libraries/{libraryId}/candidates/{candidateId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> update(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody CandidateUpdateRequest request
    ) {
        return ApiResponse.success(
                "Candidate updated successfully.",
                candidateService.update(libraryId, candidateId, request)
        );
    }

    @PatchMapping("/api/libraries/{libraryId}/candidates/{candidateId}/status")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> updateStatus(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody CandidateStatusRequest request
    ) {
        return ApiResponse.success(
                "Candidate status updated.",
                candidateService.updateStatus(libraryId, candidateId, request.status())
        );
    }

    @PostMapping(
            path = "/api/libraries/{libraryId}/candidates/{candidateId}/photo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> uploadPhoto(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @RequestPart("photo") MultipartFile photo
    ) {
        return ApiResponse.success(
                "Candidate photograph uploaded.",
                candidateService.uploadPhoto(libraryId, candidateId, photo)
        );
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/photo")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ResponseEntity<byte[]> photo(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return photoResponse(candidateService.photo(libraryId, candidateId));
    }

    @DeleteMapping("/api/libraries/{libraryId}/candidates/{candidateId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<CandidateResponse> deactivate(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(
                "Candidate deactivated.",
                candidateService.updateStatus(libraryId, candidateId, CandidateStatus.INACTIVE)
        );
    }

    @GetMapping("/api/candidates/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<CandidateResponse> current() {
        return ApiResponse.success(candidateService.getCurrent());
    }

    @PutMapping("/api/candidates/me")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<CandidateResponse> updateCurrent(
            @Valid @RequestBody CandidateUpdateRequest request
    ) {
        return ApiResponse.success("Profile updated successfully.", candidateService.updateCurrent(request));
    }

    @PostMapping(path = "/api/candidates/me/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<CandidateResponse> uploadCurrentPhoto(@RequestPart("photo") MultipartFile photo) {
        return ApiResponse.success(
                "Candidate photograph uploaded.",
                candidateService.uploadCurrentPhoto(photo)
        );
    }

    @GetMapping("/api/candidates/me/photo")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<byte[]> currentPhoto() {
        return photoResponse(candidateService.currentPhoto());
    }

    private ResponseEntity<byte[]> photoResponse(CandidatePhotoStorageService.StoredPhoto photo) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .contentLength(photo.bytes().length)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"candidate-photo\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(photo.bytes());
    }
}
