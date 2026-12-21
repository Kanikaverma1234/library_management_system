package com.librarymanagement.library;

import java.time.LocalTime;

public record PublicLibraryDetailsResponse(
        String name,
        String address,
        String contactNumber,
        String email,
        LocalTime openingTime,
        LocalTime closingTime
) {
    public static PublicLibraryDetailsResponse from(Library library) {
        return new PublicLibraryDetailsResponse(
                library.getName(),
                library.getAddress(),
                library.getContactNumber(),
                library.getEmail(),
                library.getOpeningTime(),
                library.getClosingTime()
        );
    }
}
