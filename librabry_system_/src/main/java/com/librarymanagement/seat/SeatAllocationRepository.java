package com.librarymanagement.seat;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SeatAllocationRepository extends JpaRepository<SeatAllocation, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from SeatAllocation a where a.candidateId = :candidateId "
            + "and a.status = com.librarymanagement.seat.AllocationStatus.ACTIVE")
    Optional<SeatAllocation> lockCurrentByCandidate(@Param("candidateId") UUID candidateId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from SeatAllocation a where a.seatId = :seatId "
            + "and a.status = com.librarymanagement.seat.AllocationStatus.ACTIVE")
    Optional<SeatAllocation> lockCurrentBySeat(@Param("seatId") UUID seatId);

    Optional<SeatAllocation> findByCandidateIdAndStatus(UUID candidateId, AllocationStatus status);
    List<SeatAllocation> findByCandidateIdOrderByAllocatedAtDesc(UUID candidateId);
    List<SeatAllocation> findByLibraryIdAndCandidateIdOrderByAllocatedAtDesc(UUID libraryId, UUID candidateId);
    boolean existsBySeatIdAndStatus(UUID seatId, AllocationStatus status);
    List<SeatAllocation> findByLibraryIdAndStatus(UUID libraryId, AllocationStatus status);
}
