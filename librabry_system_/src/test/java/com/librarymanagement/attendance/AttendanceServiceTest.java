package com.librarymanagement.attendance;

import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.SubscriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AttendanceServiceTest {

    private AttendanceRepository attendanceRepository;
    private CandidateRepository candidateRepository;
    private LibraryService libraryService;
    private SubscriptionService subscriptionService;
    private LibraryAccessService accessService;
    private AttendanceService service;

    @BeforeEach
    void setUp() {
        attendanceRepository = mock(AttendanceRepository.class);
        candidateRepository = mock(CandidateRepository.class);
        libraryService = mock(LibraryService.class);
        subscriptionService = mock(SubscriptionService.class);
        accessService = mock(LibraryAccessService.class);
        service = new AttendanceService(
                attendanceRepository, candidateRepository, libraryService,
                subscriptionService, accessService
        );
    }

    @Test
    void checksInEligibleCandidate() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidateId), any())).thenReturn(true);
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library(null, null));
        when(attendanceRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.empty());
        when(attendanceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AttendanceResponse response = service.checkIn(libraryId, candidateId);

        assertEquals(AttendanceStatus.CHECKED_IN, response.status());
        assertEquals(LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")), response.attendanceDate());
    }

    @Test
    void preventsDuplicateActiveCheckIn() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidateId), any())).thenReturn(true);
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library(null, null));
        when(attendanceRepository.lockCurrentByCandidate(candidateId))
                .thenReturn(Optional.of(Attendance.checkIn(libraryId, candidateId, LocalDate.now(), Instant.now())));

        assertThrows(ApiException.class, () -> service.checkIn(libraryId, candidateId));
        verify(attendanceRepository, never()).save(any());
    }

    @Test
    void checksOutAnActiveCheckIn() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Attendance attendance = Attendance.checkIn(libraryId, candidateId, LocalDate.now(), Instant.now());
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId))
                .thenReturn(Optional.of(candidate(libraryId)));
        when(attendanceRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.of(attendance));

        AttendanceResponse response = service.checkOut(libraryId, candidateId);

        assertEquals(AttendanceStatus.CHECKED_OUT, response.status());
        assertNotNull(response.checkedOutAt());
    }

    @Test
    void candidateSelfCheckInUsesOnlyAuthenticatedCandidatesProfile() {
        UUID libraryId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, userId);
        UUID candidateId = candidate.getId();
        when(accessService.currentUserId()).thenReturn(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(candidate));
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidateId), any())).thenReturn(true);
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library(null, null));
        when(attendanceRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.empty());
        when(attendanceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        AttendanceResponse response = service.checkInCurrentCandidate();

        assertEquals(AttendanceStatus.CHECKED_IN, response.status());
        verify(candidateRepository).lockByIdAndLibraryId(candidateId, libraryId);
        verify(attendanceRepository).save(any(Attendance.class));
    }

    @Test
    void candidateSelfCheckOutUsesOnlyAuthenticatedCandidatesProfile() {
        UUID libraryId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, userId);
        UUID candidateId = candidate.getId();
        Attendance attendance = Attendance.checkIn(libraryId, candidateId, LocalDate.now(), Instant.now());
        when(accessService.currentUserId()).thenReturn(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(candidate));
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId))
                .thenReturn(Optional.of(candidate));
        when(attendanceRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.of(attendance));

        AttendanceResponse response = service.checkOutCurrentCandidate();

        assertEquals(AttendanceStatus.CHECKED_OUT, response.status());
        verify(candidateRepository).lockByIdAndLibraryId(candidateId, libraryId);
    }

    @Test
    void automaticallyClosesForgottenCheckInAtLibraryClosingTime() {
        UUID libraryId = UUID.randomUUID();
        LocalDate day = LocalDate.now().minusDays(1);
        Attendance attendance = Attendance.checkIn(
                libraryId, UUID.randomUUID(), day, day.atTime(8, 0).atZone(java.time.ZoneId.of("Asia/Kolkata")).toInstant()
        );
        when(attendanceRepository.lockByStatus(AttendanceStatus.CHECKED_IN)).thenReturn(List.of(attendance));
        when(libraryService.requireLibrary(libraryId)).thenReturn(library(LocalTime.of(8, 0), LocalTime.of(20, 0)));
        when(subscriptionService.isEligible(eq(libraryId), any(), any())).thenReturn(true);

        service.autoCloseForgottenCheckIns(Instant.now());

        assertEquals(AttendanceStatus.AUTO_CLOSED, attendance.getStatus());
        assertEquals(day.atTime(20, 0).atZone(java.time.ZoneId.of("Asia/Kolkata")).toInstant(),
                attendance.getCheckedOutAt());
    }

    private Candidate candidate(UUID libraryId) {
        return candidate(libraryId, UUID.randomUUID());
    }

    private Candidate candidate(UUID libraryId, UUID userId) {
        return Candidate.create(
                libraryId, userId, "CANDIDATE-1", "Reader", "reader@example.test",
                "123456789", "Address", null, null, null, LocalDateTime.now()
        );
    }

    private Library library(LocalTime opening, LocalTime closing) {
        return Library.create("LIB", "Library", null, null, null, opening, closing, "Asia/Kolkata");
    }
}
