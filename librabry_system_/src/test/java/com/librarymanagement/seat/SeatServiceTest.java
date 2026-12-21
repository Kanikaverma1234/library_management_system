package com.librarymanagement.seat;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.room.FacilityStatus;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SeatServiceTest {

    private SeatRepository seatRepository;
    private RoomService roomService;
    private LibraryService libraryService;
    private SeatService service;

    @BeforeEach
    void setUp() {
        seatRepository = mock(SeatRepository.class);
        roomService = mock(RoomService.class);
        libraryService = mock(LibraryService.class);
        service = new SeatService(
                seatRepository, mock(SeatAllocationRepository.class), roomService, libraryService,
                mock(AuditService.class)
        );
    }

    @Test
    void createsSeatWithStoredLayoutPosition() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));
        when(seatRepository.saveAndFlush(any(Seat.class))).thenAnswer(invocation -> invocation.getArgument(0));
        SeatRequest request = new SeatRequest(
                "B03", "STANDARD", SeatStatus.AVAILABLE, null, "b", 2, 3
        );

        SeatResponse response = service.create(libraryId, roomId, request);

        assertEquals("B", response.rowLabel());
        assertEquals(2, response.blockNumber());
        assertEquals(3, response.columnNumber());
        assertEquals(FacilityStatus.ACTIVE, roomService.requireRoom(libraryId, roomId).getStatus());
    }

    @Test
    void createsBulkSeatsWithinOneRoomWithDifferentBlocks() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));
        when(seatRepository.saveAllAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        SeatBulkRequest request = new SeatBulkRequest(List.of(
                new SeatRequest("A01", "STANDARD", SeatStatus.AVAILABLE, null, "A", 1, 1),
                new SeatRequest("A02", "STANDARD", SeatStatus.AVAILABLE, null, "A", 2, 1)
        ));

        List<SeatResponse> created = service.createBulk(libraryId, roomId, request);

        assertEquals(2, created.size());
        assertEquals(1, created.get(0).blockNumber());
        assertEquals(2, created.get(1).blockNumber());
        verify(seatRepository).saveAllAndFlush(any());
    }

    @Test
    void rejectsDuplicateSeatNumbersBeforeWritingAnySeats() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));
        SeatBulkRequest request = new SeatBulkRequest(List.of(
                new SeatRequest("A01", "STANDARD", null, null, null, null, null),
                new SeatRequest("a01", "STANDARD", null, null, null, null, null)
        ));

        assertThrows(ApiException.class, () -> service.createBulk(libraryId, roomId, request));

        verify(seatRepository, never()).saveAllAndFlush(any());
    }

    @Test
    void explainsWhenSeatNumberAlreadyExistsInSelectedRoom() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));
        when(seatRepository.existsByRoomIdAndSeatNumberIgnoreCase(roomId, "A01")).thenReturn(true);

        ApiException error = assertThrows(ApiException.class, () -> service.create(libraryId, roomId,
                new SeatRequest("A01", "STANDARD", null, null, null, null, null)));

        assertEquals("Seat number A01 already exists in this room. Choose another number.", error.getMessage());
        verify(seatRepository, never()).saveAndFlush(any());
    }

    @Test
    void convertsConcurrentSeatNumberConflictToHelpfulRoomScopedError() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));
        when(seatRepository.saveAndFlush(any(Seat.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        ApiException error = assertThrows(ApiException.class, () -> service.create(libraryId, roomId,
                new SeatRequest("A01", "STANDARD", null, null, null, null, null)));

        assertTrue(error.getMessage().contains("already exists in this room"));
    }

    @Test
    void requiresAllLayoutCoordinatesTogether() {
        UUID libraryId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(null);
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, UUID.randomUUID(), "Reading Hall", null));

        assertThrows(ApiException.class, () -> service.create(libraryId, roomId,
                new SeatRequest("A01", "STANDARD", null, null, "A", null, 1)));

        verify(seatRepository, never()).saveAndFlush(any());
    }
}
