package com.librarymanagement.candidate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CandidateRegistrationRequest(
        @NotBlank @Size(max = 255) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "^[+()0-9 .-]{7,30}$") String phoneNumber,
        @NotBlank @Size(max = 5000) String address,
        LocalDate dateOfBirth,
        @Pattern(regexp = "^[A-Za-z -]{1,30}$") String gender,
        @Pattern(regexp = "^[+()0-9 .-]{7,30}$") String emergencyContact,
        @NotBlank @Size(min = 12, max = 200) String password
) {
}
