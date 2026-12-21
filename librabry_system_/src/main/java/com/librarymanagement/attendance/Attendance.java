package com.librarymanagement.attendance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "attendances")
public class Attendance {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "checked_in_at", nullable = false)
    private Instant checkedInAt;

    @Column(name = "checked_out_at")
    private Instant checkedOutAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AttendanceStatus status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected Attendance() {
    }

    public static Attendance checkIn(UUID libraryId, UUID candidateId, LocalDate date, Instant at) {
        Attendance attendance = new Attendance();
        attendance.id = UUID.randomUUID();
        attendance.libraryId = libraryId;
        attendance.candidateId = candidateId;
        attendance.attendanceDate = date;
        attendance.checkedInAt = at;
        attendance.status = AttendanceStatus.CHECKED_IN;
        return attendance;
    }

    public void checkOut(Instant at, AttendanceStatus finalStatus) {
        checkedOutAt = at;
        status = finalStatus;
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getCandidateId() { return candidateId; }
    public LocalDate getAttendanceDate() { return attendanceDate; }
    public Instant getCheckedInAt() { return checkedInAt; }
    public Instant getCheckedOutAt() { return checkedOutAt; }
    public AttendanceStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
