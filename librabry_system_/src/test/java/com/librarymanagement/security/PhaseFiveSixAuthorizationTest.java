package com.librarymanagement.security;

import com.librarymanagement.attendance.AttendanceController;
import com.librarymanagement.attendance.CandidateAttendanceController;
import com.librarymanagement.seat.CandidateSeatController;
import com.librarymanagement.seat.SeatAllocationController;
import com.librarymanagement.subscription.SubscriptionController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PhaseFiveSixAuthorizationTest {

    @Test
    void accountantCannotAllocateSeatsOrRegisterAttendance() throws NoSuchMethodException {
        String allocation = SeatAllocationController.class
                .getMethod("allocate", UUID.class, com.librarymanagement.seat.SeatAllocationRequest.class)
                .getAnnotation(PreAuthorize.class).value();
        String checkIn = AttendanceController.class
                .getMethod("checkIn", UUID.class, com.librarymanagement.attendance.AttendanceRequest.class)
                .getAnnotation(PreAuthorize.class).value();

        assertFalse(allocation.contains("ACCOUNTANT"));
        assertFalse(checkIn.contains("ACCOUNTANT"));
        assertTrue(allocation.contains("RECEPTIONIST"));
        assertTrue(checkIn.contains("RECEPTIONIST"));
    }

    @Test
    void candidateRoutesAreReadOnlyAndUseCandidateRole() throws NoSuchMethodException {
        String seat = CandidateSeatController.class.getMethod("current")
                .getAnnotation(PreAuthorize.class).value();
        String currentSubscription = SubscriptionController.class.getMethod("currentForCandidate")
                .getAnnotation(PreAuthorize.class).value();

        assertEquals("hasRole('CANDIDATE')", seat);
        assertEquals("hasRole('CANDIDATE')", currentSubscription);
        assertEquals(1, CandidateSeatController.class.getDeclaredMethods().length);
    }

    @Test
    void candidateAttendanceActionsAreRestrictedToTheirOwnCandidateSession() throws NoSuchMethodException {
        String checkIn = CandidateAttendanceController.class.getMethod("checkIn")
                .getAnnotation(PreAuthorize.class).value();
        String checkOut = CandidateAttendanceController.class.getMethod("checkOut")
                .getAnnotation(PreAuthorize.class).value();

        assertEquals("hasRole('CANDIDATE')", checkIn);
        assertEquals("hasRole('CANDIDATE')", checkOut);
    }
}
