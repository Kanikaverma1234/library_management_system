package com.librarymanagement.room;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface RoomRepository extends JpaRepository<Room, UUID>, JpaSpecificationExecutor<Room> {

    Optional<Room> findByIdAndLibraryId(UUID id, UUID libraryId);
    boolean existsByLibraryIdAndFloorIdAndNameIgnoreCase(UUID libraryId, UUID floorId, String name);
    boolean existsByLibraryIdAndFloorIdAndNameIgnoreCaseAndIdNot(
            UUID libraryId, UUID floorId, String name, UUID id
    );
    boolean existsByFloorIdAndLibraryIdAndStatus(UUID floorId, UUID libraryId, FacilityStatus status);
}
