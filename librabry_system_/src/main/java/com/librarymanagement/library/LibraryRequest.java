package com.librarymanagement.library;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record LibraryRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_-]{2,50}$") String libraryCode,
        @NotBlank @Size(max = 255) String name,
        @Size(max = 5000) String address,
        @Pattern(regexp = "^[+()0-9 .-]{5,30}$") String contactNumber,
        @Email @Size(max = 255) String email,
        LocalTime openingTime,
        LocalTime closingTime,
        @Size(max = 64) String timezone
) {
}
