package com.librarymanagement.candidate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "candidates")
public class Candidate {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @Column(name = "candidate_code", nullable = false, length = 100)
    private String candidateCode;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "phone_number", nullable = false, length = 30)
    private String phoneNumber;

    @Column(nullable = false, columnDefinition = "text")
    private String address;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(length = 30)
    private String gender;

    @Column(name = "emergency_contact", length = 30)
    private String emergencyContact;

    @Column(name = "photo_path", length = 500)
    private String photoPath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CandidateStatus status;

    @Column(name = "registration_date", nullable = false)
    private LocalDateTime registrationDate;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected Candidate() {
    }

    public static Candidate create(
            UUID libraryId,
            UUID userId,
            String candidateCode,
            String fullName,
            String email,
            String phoneNumber,
            String address,
            LocalDate dateOfBirth,
            String gender,
            String emergencyContact,
            LocalDateTime registrationDate
    ) {
        Candidate candidate = new Candidate();
        candidate.id = UUID.randomUUID();
        candidate.libraryId = libraryId;
        candidate.userId = userId;
        candidate.candidateCode = candidateCode;
        candidate.fullName = fullName;
        candidate.email = email;
        candidate.phoneNumber = phoneNumber;
        candidate.address = address;
        candidate.dateOfBirth = dateOfBirth;
        candidate.gender = gender;
        candidate.emergencyContact = emergencyContact;
        candidate.status = CandidateStatus.ACTIVE;
        candidate.registrationDate = registrationDate;
        return candidate;
    }

    public void update(
            String fullName,
            String email,
            String phoneNumber,
            String address,
            LocalDate dateOfBirth,
            String gender,
            String emergencyContact
    ) {
        this.fullName = fullName;
        this.email = email;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.emergencyContact = emergencyContact;
    }

    public void setStatus(CandidateStatus status) {
        this.status = status;
    }

    public void setPhotoPath(String photoPath) {
        this.photoPath = photoPath;
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getUserId() { return userId; }
    public String getCandidateCode() { return candidateCode; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getAddress() { return address; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getGender() { return gender; }
    public String getEmergencyContact() { return emergencyContact; }
    public String getPhotoPath() { return photoPath; }
    public CandidateStatus getStatus() { return status; }
    public LocalDateTime getRegistrationDate() { return registrationDate; }
}
