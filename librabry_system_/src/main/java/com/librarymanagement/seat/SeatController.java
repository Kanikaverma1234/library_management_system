package com.librarymanagement.seat;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/libraries/{libraryId}/seats")
public class SeatController {

    private final SeatService seatService;
    private final SeatMapService seatMapService;

    public SeatController(SeatService seatService, SeatMapService seatMapService) {
        this.seatService = seatService;
        this.seatMapService = seatMapService;
    }

    @PostMapping("/rooms/{roomId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SeatResponse> create(
            @PathVariable UUID libraryId,
            @PathVariable UUID roomId,
            @Valid @RequestBody SeatRequest request
    ) {
        return ApiResponse.success("Seat created successfully.", seatService.create(libraryId, roomId, request));
    }

    @PostMapping("/rooms/{roomId}/bulk")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<List<SeatResponse>> createBulk(
            @PathVariable UUID libraryId,
            @PathVariable UUID roomId,
            @Valid @RequestBody SeatBulkRequest request
    ) {
        return ApiResponse.success("Seats created successfully.", seatService.createBulk(libraryId, roomId, request));
    }

    @GetMapping("/map")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatMapResponse> map(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID floorId,
            @RequestParam(required = false) UUID roomId
    ) {
        return ApiResponse.success(seatMapService.get(libraryId, floorId, roomId));
    }

    @GetMapping
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaginatedResponse<SeatResponse>> search(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID roomId,
            @RequestParam(required = false) SeatStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.ASC, "seatNumber")
        );
        return ApiResponse.success(seatService.search(libraryId, roomId, status, q, pageable));
    }

    @GetMapping("/{seatId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<SeatResponse> get(@PathVariable UUID libraryId, @PathVariable UUID seatId) {
        return ApiResponse.success(seatService.get(libraryId, seatId));
    }

    @PutMapping("/{seatId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SeatResponse> update(
            @PathVariable UUID libraryId,
            @PathVariable UUID seatId,
            @Valid @RequestBody SeatRequest request
    ) {
        return ApiResponse.success("Seat updated successfully.", seatService.update(libraryId, seatId, request));
    }

    @DeleteMapping("/{seatId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SeatResponse> deactivate(@PathVariable UUID libraryId, @PathVariable UUID seatId) {
        return ApiResponse.success("Seat deactivated.", seatService.deactivate(libraryId, seatId));
    }
}
