package com.librarymanagement.seat;

import com.librarymanagement.common.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CandidateSeatController {

    private final SeatAllocationService allocationService;

    public CandidateSeatController(SeatAllocationService allocationService) {
        this.allocationService = allocationService;
    }

    @GetMapping("/api/candidates/me/seat")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<SeatAllocationResponse> current() {
        return ApiResponse.success(allocationService.currentForAuthenticatedCandidate());
    }
}
