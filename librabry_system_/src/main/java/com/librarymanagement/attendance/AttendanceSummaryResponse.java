package com.librarymanagement.attendance;

import java.util.UUID;

public record AttendanceSummaryResponse(UUID candidateId, long visitCount, long totalTimeSpentSeconds) {
}
