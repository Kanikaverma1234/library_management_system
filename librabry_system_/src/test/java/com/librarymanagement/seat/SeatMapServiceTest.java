package com.librarymanagement.seat;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SeatMapServiceTest {

    private JdbcTemplate jdbcTemplate;
    private LibraryService libraryService;
    private RoomService roomService;
    private SeatMapService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        libraryService = mock(LibraryService.class);
        roomService = mock(RoomService.class);
        service = new SeatMapService(jdbcTemplate, libraryService, roomService);
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void returnsLibraryScopedFloorRoomAndDerivedSeatStatuses() throws Exception {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID secondFloorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        UUID secondRoomId = UUID.randomUUID();
        UUID seatId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        List<String> queries = new ArrayList<>();
        when(roomService.requireRoom(libraryId, roomId))
                .thenReturn(Room.create(libraryId, floorId, "Study Hall", null));
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            queries.add(sql);
            RowMapper mapper = invocation.getArgument(1);
            if (sql.contains("from rooms r")) {
                Object[] arguments = invocation.getArguments();
                assertEquals(libraryId, arguments[2]);
                assertEquals(libraryId, arguments[3]);
                return List.of(
                        mapper.mapRow(roomRow(roomId, floorId, "Study Hall"), 0),
                        mapper.mapRow(roomRow(secondRoomId, secondFloorId, "Quiet Room"), 1)
                );
            }
            if (sql.contains("from library_floors")) {
                assertEquals(libraryId, invocation.getArgument(2));
                return List.of(
                        mapper.mapRow(floorRow(floorId, 1, "First Floor"), 0),
                        mapper.mapRow(floorRow(secondFloorId, 2, "Second Floor"), 1)
                );
            }
            assertEquals(libraryId, invocation.getArgument(2));
            assertEquals(roomId, invocation.getArgument(3));
            return List.of(mapper.mapRow(seatRow(seatId, candidateId), 0));
        }).when(jdbcTemplate).query(anyString(), any(RowMapper.class), any(Object[].class));

        SeatMapResponse response = service.get(libraryId, floorId, roomId);

        assertEquals(2, response.floors().size());
        assertEquals(1, response.rooms().size());
        assertEquals(1, response.seats().size());
        assertEquals(1, response.floors().getFirst().totalRooms());
        assertEquals(1, response.floors().getFirst().occupiedSeats());
        assertEquals("OCCUPIED", response.seats().getFirst().status());
        assertEquals(candidateId, response.seats().getFirst().candidateId());
        assertEquals(roomId, response.rooms().getFirst().id());
        assertEquals(1, response.floors().get(1).totalRooms());
        assertTrue(queries.get(0).contains("allocation.status = 'ACTIVE'"));
        assertTrue(queries.get(0).contains("attendance.status = 'CHECKED_IN'"));
        verify(libraryService).requireLibrary(libraryId);
        verify(jdbcTemplate, times(3)).query(anyString(), any(RowMapper.class), any(Object[].class));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void rejectsRoomOutsideSelectedFloorBeforeLoadingSeatDetails() {
        UUID libraryId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        doAnswer(invocation -> List.of()).when(jdbcTemplate)
                .query(anyString(), any(RowMapper.class), any(Object[].class));

        assertThrows(ApiException.class, () -> service.get(libraryId, floorId, roomId));

        verify(jdbcTemplate, times(2)).query(anyString(), any(RowMapper.class), any(Object[].class));
        verify(roomService, never()).requireRoom(any(), any());
    }

    private ResultSet roomRow(UUID roomId, UUID floorId, String name) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getObject("room_id", UUID.class)).thenReturn(roomId);
        when(row.getObject("floor_id", UUID.class)).thenReturn(floorId);
        when(row.getString("floor_name")).thenReturn("First Floor");
        when(row.getInt("floor_number")).thenReturn(1);
        when(row.getString("room_name")).thenReturn(name);
        when(row.getLong("total_seats")).thenReturn(1L);
        when(row.getLong("available_seats")).thenReturn(0L);
        when(row.getLong("assigned_seats")).thenReturn(0L);
        when(row.getLong("occupied_seats")).thenReturn(1L);
        when(row.getLong("unavailable_seats")).thenReturn(0L);
        return row;
    }

    private ResultSet floorRow(UUID floorId, int number, String name) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getObject("id", UUID.class)).thenReturn(floorId);
        when(row.getInt("floor_number")).thenReturn(number);
        when(row.getString("name")).thenReturn(name);
        return row;
    }

    private ResultSet seatRow(UUID seatId, UUID candidateId) throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getObject("id", UUID.class)).thenReturn(seatId);
        when(row.getString("seat_number")).thenReturn("A01");
        when(row.getString("seat_type")).thenReturn("STANDARD");
        when(row.getString("seat_status")).thenReturn("AVAILABLE");
        when(row.getString("operational_status")).thenReturn("OCCUPIED");
        when(row.getObject("candidate_id", UUID.class)).thenReturn(candidateId);
        when(row.getString("candidate_name")).thenReturn("Reader");
        when(row.getString("candidate_code")).thenReturn("CAND-01");
        when(row.getString("attendance_status")).thenReturn("CHECKED_IN");
        when(row.getObject("block_number", Integer.class)).thenReturn(1);
        when(row.getObject("column_number", Integer.class)).thenReturn(1);
        when(row.getString("row_label")).thenReturn("A");
        when(row.getTimestamp("allocated_at")).thenReturn(java.sql.Timestamp.from(Instant.now()));
        when(row.getTimestamp("subscription_expires_at")).thenReturn(null);
        when(row.getTimestamp("checked_in_at")).thenReturn(java.sql.Timestamp.from(Instant.now()));
        return row;
    }
}
