package com.librarymanagement.users;

import java.util.List;
import java.util.UUID;

public record UserSummaryResponse(
        UUID id,
        UUID libraryId,
        String username,
        String email,
        String fullName,
        String phoneNumber,
        AccountStatus accountStatus,
        List<String> roles
) {
}
