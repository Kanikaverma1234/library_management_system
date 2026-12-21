package com.librarymanagement.attendance;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/libraries/{libraryId}/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping("/check-in")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<AttendanceResponse> checkIn(
            @PathVariable UUID libraryId,
            @Valid @RequestBody AttendanceRequest request
    ) {
        return ApiResponse.success(
                "Candidate checked in.",
                attendanceService.checkIn(libraryId, request.candidateId())
        );
    }

    @PostMapping("/{candidateId}/check-out")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<AttendanceResponse> checkOut(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success("Candidate checked out.", attendanceService.checkOut(libraryId, candidateId));
    }

    @GetMapping
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaginatedResponse<AttendanceResponse>> search(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID candidateId,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.DESC, "checkedInAt")
        );
        return ApiResponse.success(attendanceService.search(libraryId, candidateId, date, pageable));
    }

    @GetMapping("/candidates/{candidateId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<List<AttendanceResponse>> history(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(attendanceService.history(libraryId, candidateId));
    }

    @GetMapping("/candidates/{candidateId}/summary")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<AttendanceSummaryResponse> summary(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(attendanceService.summary(libraryId, candidateId));
    }
}
