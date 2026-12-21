package com.librarymanagement.seat;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.notification.NotificationService;
import com.librarymanagement.room.FacilityStatus;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.SubscriptionService;
import com.librarymanagement.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SeatAllocationServiceTest {

    private SeatAllocationRepository allocationRepository;
    private CandidateRepository candidateRepository;
    private SeatRepository seatRepository;
    private RoomService roomService;
    private LibraryService libraryService;
    private SubscriptionService subscriptionService;
    private LibraryAccessService accessService;
    private SeatAllocationService service;

    @BeforeEach
    void setUp() {
        allocationRepository = mock(SeatAllocationRepository.class);
        candidateRepository = mock(CandidateRepository.class);
        seatRepository = mock(SeatRepository.class);
        roomService = mock(RoomService.class);
        libraryService = mock(LibraryService.class);
        subscriptionService = mock(SubscriptionService.class);
        accessService = mock(LibraryAccessService.class);
        service = new SeatAllocationService(
                allocationRepository, candidateRepository, seatRepository, roomService,
                libraryService, subscriptionService, mock(UserRepository.class),
                accessService, mock(AuditService.class), mock(NotificationService.class)
        );
    }

    @Test
    void assignsAvailableSeatAndKeepsLegacyStoredStatusCompatible() {
        UUID libraryId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        UUID candidateId = candidate.getId();
        Seat seat = Seat.create(libraryId, roomId, "A-1", "STANDARD", null);
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidateId), any())).thenReturn(true);
        when(allocationRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.empty());
        when(seatRepository.lockByIdAndLibraryId(seatId, libraryId)).thenReturn(Optional.of(seat));
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, null, "Room A", null));
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library(libraryId));
        when(allocationRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SeatAllocationResponse response = service.allocate(libraryId, candidateId, seatId);

        assertEquals(seatId, response.seatId());
        assertEquals(SeatStatus.OCCUPIED, seat.getStatus());
        verify(allocationRepository).save(any(SeatAllocation.class));
    }

    @Test
    void preventsCandidateFromReceivingASecondActiveSeat() {
        UUID libraryId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        UUID candidateId = candidate.getId();
        SeatAllocation existing = SeatAllocation.allocate(libraryId, candidateId, UUID.randomUUID(),
                java.time.Instant.now());
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidateId), any())).thenReturn(true);
        when(allocationRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.of(existing));

        assertThrows(ApiException.class, () -> service.allocate(libraryId, candidateId, UUID.randomUUID()));
        verifyNoInteractions(seatRepository);
    }

    @Test
    void rejectsUnknownCandidateBeforeTryingToLockASeat() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.empty());

        assertThrows(ApiException.class, () -> service.allocate(libraryId, candidateId, seatId));

        verifyNoInteractions(seatRepository);
        verify(allocationRepository, never()).save(any());
    }

    @Test
    void preventsAllocatingASeatWithAnActiveAllocationEvenWhenStoredStatusIsAvailable() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        Seat seat = Seat.create(libraryId, roomId, "A-1", "STANDARD", null);
        UUID seatId = seat.getId();
        SeatAllocation existing = SeatAllocation.allocate(libraryId, UUID.randomUUID(), seatId,
                java.time.Instant.now());
        when(candidateRepository.lockByIdAndLibraryId(candidate.getId(), libraryId))
                .thenReturn(Optional.of(candidate));
        when(subscriptionService.isEligible(eq(libraryId), eq(candidate.getId()), any())).thenReturn(true);
        when(allocationRepository.lockCurrentByCandidate(candidate.getId())).thenReturn(Optional.empty());
        when(seatRepository.lockByIdAndLibraryId(seatId, libraryId)).thenReturn(Optional.of(seat));
        when(allocationRepository.lockCurrentBySeat(seatId)).thenReturn(Optional.of(existing));

        assertThrows(ApiException.class, () -> service.allocate(libraryId, candidate.getId(), seatId));

        verify(allocationRepository, never()).save(any());
    }

    @Test
    void releaseMarksSeatAvailableAndRetainsAllocationRecord() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId);
        Seat seat = Seat.create(libraryId, roomId, "A-1", "STANDARD", null);
        seat.markOccupied();
        SeatAllocation allocation = SeatAllocation.allocate(libraryId, candidateId, UUID.randomUUID(),
                java.time.Instant.now());
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(allocationRepository.lockCurrentByCandidate(candidateId)).thenReturn(Optional.of(allocation));
        when(seatRepository.lockByIdAndLibraryId(allocation.getSeatId(), libraryId)).thenReturn(Optional.of(seat));

        SeatAllocationResponse response = service.release(libraryId, candidateId, "Candidate left.");

        assertEquals(AllocationStatus.RELEASED, response.status());
        assertEquals(SeatStatus.AVAILABLE, seat.getStatus());
        assertNotNull(response.releasedAt());
        verify(allocationRepository, never()).delete(any());
    }

    @Test
    void candidateCanViewAssignedSeatWhenSubscriptionIsMissing() {
        UUID libraryId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, userId);
        Seat seat = Seat.create(libraryId, roomId, "A-1", "STANDARD", null);
        seat.markOccupied();
        SeatAllocation allocation = SeatAllocation.allocate(
                libraryId, candidate.getId(), seat.getId(), java.time.Instant.now()
        );
        when(accessService.currentUserId()).thenReturn(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(candidate));
        when(candidateRepository.findByIdAndLibraryId(candidate.getId(), libraryId))
                .thenReturn(Optional.of(candidate));
        when(allocationRepository.findByCandidateIdAndStatus(candidate.getId(), AllocationStatus.ACTIVE))
                .thenReturn(Optional.of(allocation));
        when(seatRepository.findByIdAndLibraryId(seat.getId(), libraryId)).thenReturn(Optional.of(seat));

        SeatAllocationResponse response = service.currentForAuthenticatedCandidate();

        assertEquals(candidate.getId(), response.candidateId());
        assertEquals(seat.getId(), response.seatId());
        assertEquals("A-1", response.seatNumber());
        verify(subscriptionService, never()).isEligible(any(), any(), any());
    }

    @Test
    void candidateWithoutActiveAllocationGetsNotFound() {
        UUID libraryId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, userId);
        when(accessService.currentUserId()).thenReturn(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(candidate));
        when(candidateRepository.findByIdAndLibraryId(candidate.getId(), libraryId))
                .thenReturn(Optional.of(candidate));
        when(allocationRepository.findByCandidateIdAndStatus(candidate.getId(), AllocationStatus.ACTIVE))
                .thenReturn(Optional.empty());

        ApiException error = assertThrows(
                ApiException.class, service::currentForAuthenticatedCandidate
        );

        assertEquals("Candidate has no active seat allocation.", error.getMessage());
        verify(subscriptionService, never()).isEligible(any(), any(), any());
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

    private Library library(UUID libraryId) {
        return Library.create("LIB-" + libraryId.toString().substring(0, 4), "Library",
                null, null, null, null, null, "Asia/Kolkata");
    }
}
