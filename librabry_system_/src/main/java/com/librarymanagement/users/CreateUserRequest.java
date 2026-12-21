package com.librarymanagement.users;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record CreateUserRequest(
        UUID libraryId,
        @Pattern(regexp = "^[A-Za-z0-9._-]{3,100}$", message = "must be 3-100 characters using letters, numbers, '.', '_' or '-'")
        String username,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 12, max = 200) String password,
        @NotBlank @Size(max = 255) String fullName,
        @Size(max = 30) String phoneNumber,
        @NotEmpty Set<RoleName> roles
) {
}
