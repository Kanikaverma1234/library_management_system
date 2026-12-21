package com.librarymanagement.attendance;

import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.candidate.CandidateStatus;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.SubscriptionService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final CandidateRepository candidateRepository;
    private final LibraryService libraryService;
    private final SubscriptionService subscriptionService;
    private final LibraryAccessService accessService;

    public AttendanceService(
            AttendanceRepository attendanceRepository,
            CandidateRepository candidateRepository,
            LibraryService libraryService,
            SubscriptionService subscriptionService,
            LibraryAccessService accessService
    ) {
        this.attendanceRepository = attendanceRepository;
        this.candidateRepository = candidateRepository;
        this.libraryService = libraryService;
        this.subscriptionService = subscriptionService;
        this.accessService = accessService;
    }

    @Transactional
    public AttendanceResponse checkIn(UUID libraryId, UUID candidateId) {
        Candidate candidate = candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
        if (candidate.getStatus() != CandidateStatus.ACTIVE
                || !subscriptionService.isEligible(libraryId, candidateId, Instant.now())) {
            throw new ApiException("Candidate is not eligible to check in.", ErrorCode.FORBIDDEN);
        }
        Library library = libraryService.requireActiveLibrary(libraryId);
        Instant now = Instant.now();
        ZoneId zone = ZoneId.of(library.getTimezone());
        LocalDateTime localNow = LocalDateTime.ofInstant(now, zone);
        if (library.getOpeningTime() != null
                && (localNow.toLocalTime().isBefore(library.getOpeningTime())
                || !localNow.toLocalTime().isBefore(library.getClosingTime()))) {
            throw new ApiException("Library is outside its configured opening hours.", ErrorCode.CONFLICT);
        }
        if (attendanceRepository.lockCurrentByCandidate(candidateId).isPresent()) {
            throw new ApiException("Candidate already has an active check-in.", ErrorCode.CONFLICT);
        }
        Attendance attendance = attendanceRepository.save(
                Attendance.checkIn(libraryId, candidateId, localNow.toLocalDate(), now)
        );
        return AttendanceResponse.from(attendance, now);
    }

    @Transactional
    public AttendanceResponse checkOut(UUID libraryId, UUID candidateId) {
        candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
        Attendance attendance = attendanceRepository.lockCurrentByCandidate(candidateId)
                .orElseThrow(() -> new ApiException("Candidate has no active check-in.", ErrorCode.CONFLICT));
        Instant now = Instant.now();
        attendance.checkOut(now, AttendanceStatus.CHECKED_OUT);
        return AttendanceResponse.from(attendance, now);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<AttendanceResponse> search(
            UUID libraryId, UUID candidateId, LocalDate attendanceDate, Pageable pageable
    ) {
        libraryService.requireLibrary(libraryId);
        Page<Attendance> page = attendanceRepository.search(libraryId, candidateId, attendanceDate, pageable);
        Instant now = Instant.now();
        return new PaginatedResponse<>(
                page.getContent().stream().map(a -> AttendanceResponse.from(a, now)).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> history(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        Instant now = Instant.now();
        return attendanceRepository.findByCandidateIdOrderByCheckedInAtDesc(candidateId).stream()
                .map(a -> AttendanceResponse.from(a, now)).toList();
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryResponse summary(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        Instant now = Instant.now();
        List<Attendance> entries = attendanceRepository.findByCandidateIdOrderByCheckedInAtDesc(candidateId);
        long seconds = entries.stream()
                .mapToLong(entry -> AttendanceResponse.from(entry, now).timeSpentSeconds())
                .sum();
        return new AttendanceSummaryResponse(candidateId, entries.size(), seconds);
    }

    @Transactional(readOnly = true)
    public List<AttendanceResponse> currentCandidateHistory() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return history(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional(readOnly = true)
    public AttendanceSummaryResponse currentCandidateSummary() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return summary(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional
    public AttendanceResponse checkInCurrentCandidate() {
        Candidate candidate = currentCandidate();
        return checkIn(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional
    public AttendanceResponse checkOutCurrentCandidate() {
        Candidate candidate = currentCandidate();
        return checkOut(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional
    public void autoCloseForgottenCheckIns(Instant now) {
        List<Attendance> open = attendanceRepository.lockByStatus(AttendanceStatus.CHECKED_IN);
        for (Attendance attendance : open) {
            Library library = libraryService.requireLibrary(attendance.getLibraryId());
            if (!subscriptionService.isEligible(attendance.getLibraryId(), attendance.getCandidateId(), now)) {
                attendance.checkOut(now, AttendanceStatus.AUTO_CLOSED);
                continue;
            }
            ZoneId zone = ZoneId.of(library.getTimezone());
            LocalTime close = library.getClosingTime() == null
                    ? LocalTime.of(23, 59, 59, 999_000_000)
                    : library.getClosingTime();
            Instant closeAt = LocalDateTime.of(attendance.getAttendanceDate(), close).atZone(zone).toInstant();
            if (!now.isBefore(closeAt)) {
                attendance.checkOut(closeAt.isBefore(attendance.getCheckedInAt())
                                ? attendance.getCheckedInAt() : closeAt,
                        AttendanceStatus.AUTO_CLOSED);
            }
        }
    }

    private Candidate requireCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private Candidate currentCandidate() {
        return candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
    }
}
