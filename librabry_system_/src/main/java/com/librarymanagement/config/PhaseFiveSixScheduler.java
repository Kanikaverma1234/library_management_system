package com.librarymanagement.config;

import com.librarymanagement.attendance.AttendanceService;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryRepository;
import com.librarymanagement.seat.SeatAllocationService;
import com.librarymanagement.subscription.SubscriptionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class PhaseFiveSixScheduler {

    private final SubscriptionService subscriptionService;
    private final AttendanceService attendanceService;
    private final SeatAllocationService allocationService;
    private final LibraryRepository libraryRepository;

    public PhaseFiveSixScheduler(
            SubscriptionService subscriptionService,
            AttendanceService attendanceService,
            SeatAllocationService allocationService,
            LibraryRepository libraryRepository
    ) {
        this.subscriptionService = subscriptionService;
        this.attendanceService = attendanceService;
        this.allocationService = allocationService;
        this.libraryRepository = libraryRepository;
    }

    @Scheduled(fixedDelay = 60_000)
    public void maintainSubscriptionAndAttendanceState() {
        Instant now = Instant.now();
        subscriptionService.updateExpiredStatuses();
        attendanceService.autoCloseForgottenCheckIns(now);
        for (Library library : libraryRepository.findAll()) {
            allocationService.releaseExpiredAllocations(library.getId(), now);
        }
    }
}
