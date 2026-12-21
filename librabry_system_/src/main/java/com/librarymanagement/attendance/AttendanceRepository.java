package com.librarymanagement.attendance;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository extends JpaRepository<Attendance, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Attendance a where a.candidateId = :candidateId "
            + "and a.status = com.librarymanagement.attendance.AttendanceStatus.CHECKED_IN")
    Optional<Attendance> lockCurrentByCandidate(@Param("candidateId") UUID candidateId);

    Optional<Attendance> findByCandidateIdAndStatus(UUID candidateId, AttendanceStatus status);
    List<Attendance> findByCandidateIdOrderByCheckedInAtDesc(UUID candidateId);

    @Query("""
            select a from Attendance a
            where a.libraryId = :libraryId
              and (:candidateId is null or a.candidateId = :candidateId)
              and (:attendanceDate is null or a.attendanceDate = :attendanceDate)
            """)
    Page<Attendance> search(
            @Param("libraryId") UUID libraryId,
            @Param("candidateId") UUID candidateId,
            @Param("attendanceDate") java.time.LocalDate attendanceDate,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Attendance a where a.status = :status")
    List<Attendance> lockByStatus(@Param("status") AttendanceStatus status);
}
