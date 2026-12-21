package com.librarymanagement.library;

import java.time.LocalTime;
import java.util.UUID;

public record LibraryResponse(
        UUID id,
        String libraryCode,
        String name,
        String address,
        String contactNumber,
        String email,
        LocalTime openingTime,
        LocalTime closingTime,
        LibraryStatus status,
        String timezone
) {
    public static LibraryResponse from(Library library) {
        return new LibraryResponse(
                library.getId(),
                library.getLibraryCode(),
                library.getName(),
                library.getAddress(),
                library.getContactNumber(),
                library.getEmail(),
                library.getOpeningTime(),
                library.getClosingTime(),
                library.getStatus(),
                library.getTimezone()
        );
    }
}
