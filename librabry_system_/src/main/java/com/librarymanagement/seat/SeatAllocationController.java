package com.librarymanagement.seat;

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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/libraries/{libraryId}")
public class SeatAllocationController {

    private final SeatAllocationService allocationService;

    public SeatAllocationController(SeatAllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @PostMapping("/allocations")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatAllocationResponse> allocate(
            @PathVariable UUID libraryId,
            @Valid @RequestBody SeatAllocationRequest request
    ) {
        return ApiResponse.success(
                "Seat allocated.",
                allocationService.allocate(libraryId, request.candidateId(), request.seatId())
        );
    }

    @PostMapping("/allocations/{candidateId}/reassign")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatAllocationResponse> reassign(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody SeatReassignmentRequest request
    ) {
        return ApiResponse.success(
                "Seat reassigned.",
                allocationService.reassign(libraryId, candidateId, request.seatId())
        );
    }

    @PostMapping("/allocations/{candidateId}/release")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatAllocationResponse> release(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody(required = false) SeatReleaseRequest request
    ) {
        return ApiResponse.success(
                "Seat released.",
                allocationService.release(libraryId, candidateId, request == null ? null : request.reason())
        );
    }

    @GetMapping("/candidates/{candidateId}/allocation")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatAllocationResponse> current(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(allocationService.current(libraryId, candidateId));
    }

    @GetMapping("/candidates/{candidateId}/allocation/history")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<List<SeatAllocationResponse>> history(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(allocationService.history(libraryId, candidateId));
    }

    @GetMapping("/allocations/seats")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaginatedResponse<SeatResponse>> seats(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID floorId,
            @RequestParam(required = false) UUID roomId,
            @RequestParam(required = false) SeatStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.ASC, "seatNumber")
        );
        return ApiResponse.success(allocationService.filterSeats(libraryId, floorId, roomId, status, pageable));
    }

}
