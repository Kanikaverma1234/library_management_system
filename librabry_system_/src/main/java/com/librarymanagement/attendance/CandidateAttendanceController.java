package com.librarymanagement.attendance;

import com.librarymanagement.common.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CandidateAttendanceController {

    private final AttendanceService attendanceService;

    public CandidateAttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/api/candidates/me/attendance")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<List<AttendanceResponse>> history() {
        return ApiResponse.success(attendanceService.currentCandidateHistory());
    }

    @GetMapping("/api/candidates/me/attendance/summary")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<AttendanceSummaryResponse> summary() {
        return ApiResponse.success(attendanceService.currentCandidateSummary());
    }

    @PostMapping("/api/candidates/me/attendance/check-in")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<AttendanceResponse> checkIn() {
        return ApiResponse.success("You are checked in.", attendanceService.checkInCurrentCandidate());
    }

    @PostMapping("/api/candidates/me/attendance/check-out")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<AttendanceResponse> checkOut() {
        return ApiResponse.success("You are checked out.", attendanceService.checkOutCurrentCandidate());
    }
}
