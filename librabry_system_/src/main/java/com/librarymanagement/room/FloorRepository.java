package com.librarymanagement.room;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FloorRepository extends JpaRepository<LibraryFloor, UUID> {
    List<LibraryFloor> findByLibraryIdOrderByFloorNumber(UUID libraryId);
    Optional<LibraryFloor> findByIdAndLibraryId(UUID id, UUID libraryId);
    boolean existsByIdAndLibraryIdAndStatus(UUID id, UUID libraryId, String status);
}
