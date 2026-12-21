package com.librarymanagement.room;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.seat.SeatRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final SeatRepository seatRepository;
    private final LibraryService libraryService;
    private final AuditService auditService;

    public RoomService(
            RoomRepository roomRepository,
            FloorRepository floorRepository,
            SeatRepository seatRepository,
            LibraryService libraryService,
            AuditService auditService
    ) {
        this.roomRepository = roomRepository;
        this.floorRepository = floorRepository;
        this.seatRepository = seatRepository;
        this.libraryService = libraryService;
        this.auditService = auditService;
    }

    @Transactional
    public FloorResponse createFloor(UUID libraryId, FloorRequest request) {
        libraryService.requireActiveLibrary(libraryId);
        LibraryFloor floor = floorRepository.save(LibraryFloor.create(
                libraryId, request.floorNumber(), request.name().trim(), LibraryService.normalize(request.description())
        ));
        auditService.record("FLOOR", floor.getId(), libraryId, "CREATED", "Library floor created.");
        return FloorResponse.from(floor);
    }

    @Transactional(readOnly = true)
    public List<FloorResponse> floors(UUID libraryId) {
        libraryService.requireLibrary(libraryId);
        return floorRepository.findByLibraryIdOrderByFloorNumber(libraryId)
                .stream().map(FloorResponse::from).toList();
    }

    @Transactional
    public FloorResponse updateFloor(UUID libraryId, UUID floorId, FloorRequest request) {
        LibraryFloor floor = requireFloor(libraryId, floorId);
        floor.update(request.floorNumber(), request.name().trim(), LibraryService.normalize(request.description()));
        auditService.record("FLOOR", floor.getId(), libraryId, "UPDATED", "Library floor updated.");
        return FloorResponse.from(floor);
    }

    @Transactional
    public FloorResponse deactivateFloor(UUID libraryId, UUID floorId) {
        LibraryFloor floor = requireFloor(libraryId, floorId);
        if (roomRepository.existsByFloorIdAndLibraryIdAndStatus(
                floorId, libraryId, FacilityStatus.ACTIVE)) {
            throw new ApiException("Move or deactivate rooms on this floor before deactivating it.",
                    ErrorCode.CONFLICT);
        }
        floor.deactivate();
        auditService.record("FLOOR", floor.getId(), libraryId, "DEACTIVATED", "Library floor deactivated.");
        return FloorResponse.from(floor);
    }

    @Transactional
    public RoomResponse createRoom(UUID libraryId, RoomRequest request) {
        libraryService.requireActiveLibrary(libraryId);
        UUID floorId = validateFloor(libraryId, request.floorId());
        String name = request.name().trim();
        ensureRoomNameAvailable(libraryId, floorId, name, null);
        Room room;
        try {
            room = roomRepository.saveAndFlush(Room.create(
                    libraryId, floorId, name, LibraryService.normalize(request.description())
            ));
        } catch (DataIntegrityViolationException exception) {
            throw roomCreationConflict(exception);
        }
        auditService.record("ROOM", room.getId(), libraryId, "CREATED", "Library room created.");
        return RoomResponse.from(room);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<RoomResponse> searchRooms(
            UUID libraryId, UUID floorId, FacilityStatus status, String search, Pageable pageable
    ) {
        libraryService.requireLibrary(libraryId);
        if (floorId != null) {
            requireFloor(libraryId, floorId);
        }
        Specification<Room> specification = (root, query, criteriaBuilder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(criteriaBuilder.equal(root.get("libraryId"), libraryId));
            if (floorId != null) {
                predicates.add(criteriaBuilder.equal(root.get("floorId"), floorId));
            }
            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }
            String normalizedSearch = LibraryService.normalize(search);
            if (normalizedSearch != null) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("name")),
                        "%" + normalizedSearch.toLowerCase(Locale.ROOT) + "%"
                ));
            }
            return criteriaBuilder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        Page<Room> result = roomRepository.findAll(specification, pageable);
        return new PaginatedResponse<>(
                result.getContent().stream().map(RoomResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional
    public RoomResponse updateRoom(UUID libraryId, UUID roomId, RoomRequest request) {
        Room room = requireRoom(libraryId, roomId);
        UUID floorId = validateFloor(libraryId, request.floorId());
        String name = request.name().trim();
        ensureRoomNameAvailable(libraryId, floorId, name, roomId);
        room.update(floorId, name, LibraryService.normalize(request.description()));
        auditService.record("ROOM", room.getId(), libraryId, "UPDATED", "Library room updated.");
        return RoomResponse.from(room);
    }

    @Transactional
    public RoomResponse deactivateRoom(UUID libraryId, UUID roomId) {
        Room room = requireRoom(libraryId, roomId);
        if (seatRepository.existsByRoomIdAndStatusNot(roomId, com.librarymanagement.seat.SeatStatus.INACTIVE)) {
            throw new ApiException("Deactivate all active seats before deactivating this room.", ErrorCode.CONFLICT);
        }
        room.deactivate();
        auditService.record("ROOM", room.getId(), libraryId, "DEACTIVATED", "Library room deactivated.");
        return RoomResponse.from(room);
    }

    public Room requireRoom(UUID libraryId, UUID roomId) {
        return roomRepository.findByIdAndLibraryId(roomId, libraryId)
                .orElseThrow(() -> new ApiException("Room not found.", ErrorCode.NOT_FOUND));
    }

    private LibraryFloor requireFloor(UUID libraryId, UUID floorId) {
        return floorRepository.findByIdAndLibraryId(floorId, libraryId)
                .orElseThrow(() -> new ApiException("Floor not found.", ErrorCode.NOT_FOUND));
    }

    private UUID validateFloor(UUID libraryId, UUID floorId) {
        if (floorId == null) {
            throw new ApiException("Select a floor before creating a room.", ErrorCode.VALIDATION_ERROR);
        }
        LibraryFloor floor = requireFloor(libraryId, floorId);
        if (floor.getStatus() != FacilityStatus.ACTIVE) {
            throw new ApiException("Cannot use an inactive floor.", ErrorCode.CONFLICT);
        }
        return floorId;
    }

    private void ensureRoomNameAvailable(UUID libraryId, UUID floorId, String name, UUID excludingRoomId) {
        boolean exists = excludingRoomId == null
                ? roomRepository.existsByLibraryIdAndFloorIdAndNameIgnoreCase(libraryId, floorId, name)
                : roomRepository.existsByLibraryIdAndFloorIdAndNameIgnoreCaseAndIdNot(
                        libraryId, floorId, name, excludingRoomId
                );
        if (exists) {
            throw new ApiException("A room with this name already exists on the selected floor.",
                    ErrorCode.CONFLICT);
        }
    }

    private ApiException roomCreationConflict(DataIntegrityViolationException exception) {
        String databaseMessage = exception.getMostSpecificCause().getMessage();
        if (databaseMessage != null && databaseMessage.contains("uq_rooms_library_name")) {
            return new ApiException(
                    "The database still has the old library-wide room-name constraint. Restart the backend so Flyway can apply migration V7, then try again.",
                    ErrorCode.CONFLICT
            );
        }
        if (databaseMessage != null && (databaseMessage.contains("uq_rooms_library_floor_name_lower_unique")
                || databaseMessage.contains("uq_rooms_library_unassigned_name_lower_unique"))) {
            return new ApiException("A room with this name already exists on the selected floor.",
                    ErrorCode.CONFLICT);
        }
        return new ApiException(
                "The room conflicts with existing library data. Refresh the floors and try again with a unique room name.",
                ErrorCode.CONFLICT
        );
    }
}
