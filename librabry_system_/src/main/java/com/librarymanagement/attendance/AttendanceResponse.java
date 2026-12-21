package com.librarymanagement.attendance;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record AttendanceResponse(
        UUID id,
        UUID libraryId,
        UUID candidateId,
        LocalDate attendanceDate,
        Instant checkedInAt,
        Instant checkedOutAt,
        AttendanceStatus status,
        long timeSpentSeconds
) {
    public static AttendanceResponse from(Attendance attendance, Instant now) {
        Instant end = attendance.getCheckedOutAt() == null ? now : attendance.getCheckedOutAt();
        long seconds = Math.max(0, Duration.between(attendance.getCheckedInAt(), end).getSeconds());
        return new AttendanceResponse(
                attendance.getId(), attendance.getLibraryId(), attendance.getCandidateId(),
                attendance.getAttendanceDate(), attendance.getCheckedInAt(),
                attendance.getCheckedOutAt(), attendance.getStatus(), seconds
        );
    }
}
