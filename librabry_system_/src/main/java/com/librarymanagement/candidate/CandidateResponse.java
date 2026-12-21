package com.librarymanagement.candidate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record CandidateResponse(
        UUID id,
        UUID libraryId,
        String candidateId,
        String fullName,
        String email,
        String phoneNumber,
        String address,
        LocalDate dateOfBirth,
        String gender,
        String emergencyContact,
        CandidateStatus status,
        LocalDateTime registrationDate,
        boolean photoAvailable
) {
    public static CandidateResponse from(Candidate candidate) {
        return new CandidateResponse(
                candidate.getId(),
                candidate.getLibraryId(),
                candidate.getCandidateCode(),
                candidate.getFullName(),
                candidate.getEmail(),
                candidate.getPhoneNumber(),
                candidate.getAddress(),
                candidate.getDateOfBirth(),
                candidate.getGender(),
                candidate.getEmergencyContact(),
                candidate.getStatus(),
                candidate.getRegistrationDate(),
                candidate.getPhotoPath() != null
        );
    }
}
