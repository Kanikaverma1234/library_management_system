package com.librarymanagement.seat;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.candidate.CandidateStatus;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.notification.NotificationService;
import com.librarymanagement.notification.NotificationType;
import com.librarymanagement.room.FacilityStatus;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.SubscriptionService;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class SeatAllocationService {

    private final SeatAllocationRepository allocationRepository;
    private final CandidateRepository candidateRepository;
    private final SeatRepository seatRepository;
    private final RoomService roomService;
    private final LibraryService libraryService;
    private final SubscriptionService subscriptionService;
    private final UserRepository userRepository;
    private final LibraryAccessService accessService;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public SeatAllocationService(
            SeatAllocationRepository allocationRepository,
            CandidateRepository candidateRepository,
            SeatRepository seatRepository,
            RoomService roomService,
            LibraryService libraryService,
            SubscriptionService subscriptionService,
            UserRepository userRepository,
            LibraryAccessService accessService,
            AuditService auditService,
            NotificationService notificationService
    ) {
        this.allocationRepository = allocationRepository;
        this.candidateRepository = candidateRepository;
        this.seatRepository = seatRepository;
        this.roomService = roomService;
        this.libraryService = libraryService;
        this.subscriptionService = subscriptionService;
        this.userRepository = userRepository;
        this.accessService = accessService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional
    public SeatAllocationResponse allocate(UUID libraryId, UUID candidateId, UUID seatId) {
        Candidate candidate = lockCandidate(libraryId, candidateId);
        ensureEligible(candidate);
        if (allocationRepository.lockCurrentByCandidate(candidateId).isPresent()) {
            throw new ApiException("Candidate already has an allocated seat.", ErrorCode.CONFLICT);
        }
        Seat seat = lockSeat(libraryId, seatId);
        ensureAvailableSeat(libraryId, seat);
        SeatAllocation allocation = allocationRepository.save(
                SeatAllocation.allocate(libraryId, candidateId, seatId, Instant.now())
        );
        seat.markOccupied();
        auditService.record("SEAT_ALLOCATION", allocation.getId(), libraryId,
                "ALLOCATED", "Seat allocated to candidate.");
        notificationService.notifyCandidate(candidateId, NotificationType.SEAT_ALLOCATION,
                "Seat allocated", "A seat has been assigned to your account.", null);
        return SeatAllocationResponse.from(allocation, seat);
    }

    @Transactional
    public SeatAllocationResponse reassign(UUID libraryId, UUID candidateId, UUID targetSeatId) {
        Candidate candidate = lockCandidate(libraryId, candidateId);
        ensureEligible(candidate);
        SeatAllocation current = allocationRepository.lockCurrentByCandidate(candidateId)
                .orElseThrow(() -> new ApiException("Candidate has no active seat allocation.", ErrorCode.NOT_FOUND));
        if (current.getSeatId().equals(targetSeatId)) {
            throw new ApiException("Candidate is already assigned to this seat.", ErrorCode.CONFLICT);
        }

        List<UUID> lockOrder = List.of(current.getSeatId(), targetSeatId).stream()
                .distinct().sorted(Comparator.comparing(UUID::toString)).toList();
        Seat oldSeat = null;
        Seat targetSeat = null;
        for (UUID id : lockOrder) {
            Seat locked = lockSeat(libraryId, id);
            if (id.equals(current.getSeatId())) {
                oldSeat = locked;
            } else {
                targetSeat = locked;
            }
        }
        if (targetSeat == null || oldSeat == null) {
            throw new ApiException("Seat allocation could not be completed.", ErrorCode.CONFLICT);
        }
        ensureAvailableSeat(libraryId, targetSeat);
        Instant now = Instant.now();
        current.release(now, "Reassigned to another seat.");
        oldSeat.markAvailable();
        SeatAllocation allocation = allocationRepository.save(
                SeatAllocation.allocate(libraryId, candidateId, targetSeatId, now)
        );
        targetSeat.markOccupied();
        auditService.record("SEAT_ALLOCATION", current.getId(), libraryId,
                "RELEASED", "Seat released during reassignment.");
        auditService.record("SEAT_ALLOCATION", allocation.getId(), libraryId,
                "ALLOCATED", "Seat reassigned to candidate.");
        notificationService.notifyCandidate(candidateId, NotificationType.SEAT_ALLOCATION,
                "Seat reassigned", "Your assigned seat has changed.", null);
        return SeatAllocationResponse.from(allocation, targetSeat);
    }

    @Transactional
    public SeatAllocationResponse release(UUID libraryId, UUID candidateId, String reason) {
        lockCandidate(libraryId, candidateId);
        SeatAllocation allocation = allocationRepository.lockCurrentByCandidate(candidateId)
                .orElseThrow(() -> new ApiException("Candidate has no active seat allocation.", ErrorCode.NOT_FOUND));
        Seat seat = lockSeat(libraryId, allocation.getSeatId());
        allocation.release(Instant.now(), reason == null || reason.isBlank() ? "Released by staff." : reason.trim());
        seat.markAvailable();
        auditService.record("SEAT_ALLOCATION", allocation.getId(), libraryId, "RELEASED",
                "Seat allocation released.");
        notificationService.notifyCandidate(candidateId, NotificationType.SEAT_ALLOCATION,
                "Seat released", "Your seat allocation has been released.", null);
        return SeatAllocationResponse.from(allocation, seat);
    }

    @Transactional(readOnly = true)
    public SeatAllocationResponse current(UUID libraryId, UUID candidateId) {
        Candidate candidate = requireCandidate(libraryId, candidateId);
        return allocationRepository.findByCandidateIdAndStatus(candidate.getId(), AllocationStatus.ACTIVE)
                .map(allocation -> SeatAllocationResponse.from(
                        allocation, requireSeat(libraryId, allocation.getSeatId())))
                .orElseThrow(() -> new ApiException("Candidate has no active seat allocation.", ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<SeatAllocationResponse> history(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        return allocationRepository.findByLibraryIdAndCandidateIdOrderByAllocatedAtDesc(libraryId, candidateId)
                .stream().map(allocation -> SeatAllocationResponse.from(
                        allocation, requireSeat(libraryId, allocation.getSeatId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<SeatResponse> filterSeats(
            UUID libraryId, UUID floorId, UUID roomId, SeatStatus status, Pageable pageable
    ) {
        libraryService.requireLibrary(libraryId);
        Page<Seat> page = seatRepository.filterByLocation(libraryId, floorId, roomId, status, pageable);
        return new PaginatedResponse<>(
                page.getContent().stream().map(SeatResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional
    public void releaseExpiredAllocations(UUID libraryId, Instant now) {
        for (SeatAllocation allocation : allocationRepository.findByLibraryIdAndStatus(
                libraryId, AllocationStatus.ACTIVE
        )) {
            lockCandidate(libraryId, allocation.getCandidateId());
            SeatAllocation current = allocationRepository.lockCurrentByCandidate(allocation.getCandidateId())
                    .orElse(null);
            if (current != null
                    && !subscriptionService.isEligible(libraryId, current.getCandidateId(), now)) {
                Seat seat = lockSeat(libraryId, current.getSeatId());
                current.release(now, "Subscription eligibility ended.");
                seat.markAvailable();
                auditService.record("SEAT_ALLOCATION", current.getId(), libraryId, "RELEASED",
                        "Seat released because candidate eligibility ended.");
                notificationService.notifyCandidate(current.getCandidateId(), NotificationType.SEAT_ALLOCATION,
                        "Seat released", "Your seat was released because your library access eligibility ended.",
                        "seat-release:" + current.getId());
            }
        }
    }

    public SeatAllocationResponse currentForAuthenticatedCandidate() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return current(candidate.getLibraryId(), candidate.getId());
    }

    private Candidate lockCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private Candidate requireCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private Seat lockSeat(UUID libraryId, UUID seatId) {
        return seatRepository.lockByIdAndLibraryId(seatId, libraryId)
                .orElseThrow(() -> new ApiException("Seat not found.", ErrorCode.NOT_FOUND));
    }

    private Seat requireSeat(UUID libraryId, UUID seatId) {
        return seatRepository.findByIdAndLibraryId(seatId, libraryId)
                .orElseThrow(() -> new ApiException("Seat not found.", ErrorCode.NOT_FOUND));
    }

    private void ensureEligible(Candidate candidate) {
        if (candidate.getStatus() != CandidateStatus.ACTIVE
                || !subscriptionService.isEligible(candidate.getLibraryId(), candidate.getId(), Instant.now())) {
            throw new ApiException("Candidate is not eligible for seat allocation.", ErrorCode.FORBIDDEN);
        }
        libraryService.requireActiveLibrary(candidate.getLibraryId());
    }

    private void ensureAvailableSeat(UUID libraryId, Seat seat) {
        if (seat.getStatus() != SeatStatus.AVAILABLE
                || allocationRepository.lockCurrentBySeat(seat.getId()).isPresent()) {
            throw new ApiException("Seat is not available.", ErrorCode.CONFLICT);
        }
        libraryService.requireActiveLibrary(libraryId);
        Room room = roomService.requireRoom(libraryId, seat.getRoomId());
        if (room.getStatus() != FacilityStatus.ACTIVE) {
            throw new ApiException("Seat room is inactive.", ErrorCode.CONFLICT);
        }
    }
}
