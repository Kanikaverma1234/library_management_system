package com.librarymanagement.room;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.seat.SeatRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RoomServiceTest {

    private RoomRepository roomRepository;
    private FloorRepository floorRepository;
    private LibraryService libraryService;
    private RoomService service;

    @BeforeEach
    void setUp() {
        roomRepository = mock(RoomRepository.class);
        floorRepository = mock(FloorRepository.class);
        libraryService = mock(LibraryService.class);
        service = new RoomService(
                roomRepository,
                floorRepository,
                mock(SeatRepository.class),
                libraryService,
                mock(AuditService.class)
        );
    }

    @Test
    void allowsSameRoomNameOnDifferentFloors() {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library());
        when(floorRepository.findByIdAndLibraryId(floorId, libraryId))
                .thenReturn(Optional.of(LibraryFloor.create(libraryId, 1, "First floor", null)));
        when(roomRepository.existsByLibraryIdAndFloorIdAndNameIgnoreCase(libraryId, floorId, "Study room"))
                .thenReturn(false);
        when(roomRepository.saveAndFlush(any(Room.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RoomResponse result = service.createRoom(libraryId, new RoomRequest(floorId, " Study room ", null));

        assertEquals(libraryId, result.libraryId());
        assertEquals(floorId, result.floorId());
        assertEquals("Study room", result.name());
        verify(roomRepository).saveAndFlush(any(Room.class));
    }

    @Test
    void rejectsRoomWithoutFloor() {
        UUID libraryId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library());

        ApiException error = assertThrows(ApiException.class,
                () -> service.createRoom(libraryId, new RoomRequest(null, "Study room", null)));

        assertEquals("Select a floor before creating a room.", error.getMessage());
        verifyNoInteractions(floorRepository, roomRepository);
    }

    @Test
    void explainsDuplicateRoomNameOnSameFloor() {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library());
        when(floorRepository.findByIdAndLibraryId(floorId, libraryId))
                .thenReturn(Optional.of(LibraryFloor.create(libraryId, 1, "Ground floor", null)));
        when(roomRepository.existsByLibraryIdAndFloorIdAndNameIgnoreCase(libraryId, floorId, "Study room"))
                .thenReturn(true);

        ApiException error = assertThrows(ApiException.class,
                () -> service.createRoom(libraryId, new RoomRequest(floorId, "Study room", null)));

        assertEquals("A room with this name already exists on the selected floor.", error.getMessage());
        verify(roomRepository, never()).saveAndFlush(any(Room.class));
    }

    @Test
    void explainsWhenDatabaseNeedsRoomNameMigration() {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(library());
        when(floorRepository.findByIdAndLibraryId(floorId, libraryId))
                .thenReturn(Optional.of(LibraryFloor.create(libraryId, 1, "Ground floor", null)));
        when(roomRepository.existsByLibraryIdAndFloorIdAndNameIgnoreCase(libraryId, floorId, "Study room"))
                .thenReturn(false);
        when(roomRepository.saveAndFlush(any(Room.class))).thenThrow(new DataIntegrityViolationException(
                "Room name conflict", new RuntimeException("uq_rooms_library_name")
        ));

        ApiException error = assertThrows(ApiException.class,
                () -> service.createRoom(libraryId, new RoomRequest(floorId, "Study room", null)));

        assertEquals(
                "The database still has the old library-wide room-name constraint. Restart the backend so Flyway can apply migration V7, then try again.",
                error.getMessage()
        );
    }

    @Test
    void searchesRoomsWithOnlyProvidedFilters() {
        UUID libraryId = UUID.randomUUID();
        var pageable = PageRequest.of(0, 20);
        when(roomRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        var result = service.searchRooms(libraryId, null, null, null, pageable);

        assertEquals(0, result.totalElements());
        verify(roomRepository).findAll(any(Specification.class), eq(pageable));
    }

    private Library library() {
        return Library.create("SUPREME", "Supreme Library", null, null, null, null, null, "Asia/Kolkata");
    }
}
