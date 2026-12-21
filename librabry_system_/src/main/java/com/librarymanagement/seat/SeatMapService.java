package com.librarymanagement.seat;

import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SeatMapService {

    private static final String SEAT_STATE_CTE = """
            with seat_state as (
                select s.id, s.library_id, s.room_id, s.seat_number, s.seat_type, s.status as seat_status,
                       s.description, s.row_label, s.block_number, s.column_number,
                       allocation.candidate_id, allocation.allocated_at,
                       candidate.full_name as candidate_name, candidate.candidate_code,
                       coalesce(subscription.status, case when trial.candidate_id is not null then 'TRIAL' end)
                           as subscription_status,
                       coalesce(subscription.expires_at, trial.expires_at) as subscription_expires_at,
                       attendance.checked_in_at,
                       attendance.status as attendance_status,
                       case
                           when s.status in ('INACTIVE', 'MAINTENANCE') then s.status
                           when allocation.id is not null and attendance.id is not null then 'OCCUPIED'
                           when allocation.id is not null then 'ASSIGNED'
                           when s.status = 'OCCUPIED' then 'OCCUPIED'
                           else 'AVAILABLE'
                       end as operational_status
                from seats s
                left join seat_allocations allocation
                    on allocation.seat_id = s.id and allocation.status = 'ACTIVE'
                left join candidates candidate
                    on candidate.id = allocation.candidate_id and candidate.library_id = s.library_id
                left join attendances attendance
                    on attendance.candidate_id = allocation.candidate_id and attendance.status = 'CHECKED_IN'
                left join lateral (
                    select candidate_subscription.status, candidate_subscription.expires_at
                    from candidate_subscriptions candidate_subscription
                    where candidate_subscription.candidate_id = allocation.candidate_id
                    order by candidate_subscription.starts_at desc, candidate_subscription.created_at desc
                    limit 1
                ) subscription on true
                left join candidate_trials trial
                    on trial.candidate_id = allocation.candidate_id
                       and trial.status = 'ACTIVE' and trial.expires_at > current_timestamp
                where s.library_id = ?
            )
            """;

    private static final RowMapper<RoomSeatSummary> ROOM_MAPPER = (rs, rowNum) -> new RoomSeatSummary(
            rs.getObject("room_id", UUID.class),
            rs.getObject("floor_id", UUID.class),
            rs.getString("floor_name"),
            rs.getInt("floor_number"),
            rs.getString("room_name"),
            rs.getLong("total_seats"),
            rs.getLong("available_seats"),
            rs.getLong("assigned_seats"),
            rs.getLong("occupied_seats"),
            rs.getLong("unavailable_seats")
    );

    private final JdbcTemplate jdbcTemplate;
    private final LibraryService libraryService;
    private final RoomService roomService;

    public SeatMapService(JdbcTemplate jdbcTemplate, LibraryService libraryService, RoomService roomService) {
        this.jdbcTemplate = jdbcTemplate;
        this.libraryService = libraryService;
        this.roomService = roomService;
    }

    @Transactional(readOnly = true)
    public SeatMapResponse get(UUID libraryId, UUID floorId, UUID roomId) {
        libraryService.requireLibrary(libraryId);
        List<RoomSeatSummary> allRooms = loadRooms(libraryId);
        List<FloorSeatSummary> floors = loadFloors(libraryId, allRooms);
        if (floorId != null && floors.stream().noneMatch(floor -> floor.id().equals(floorId))) {
            throw new ApiException("Floor not found or inactive.", ErrorCode.NOT_FOUND);
        }
        List<RoomSeatSummary> rooms = floorId == null ? allRooms
                : allRooms.stream().filter(room -> room.floorId().equals(floorId)).toList();
        if (roomId != null && rooms.stream().noneMatch(room -> room.id().equals(roomId))) {
            throw new ApiException("Room not found on the selected active floor.", ErrorCode.NOT_FOUND);
        }

        List<SeatMapSeat> seats = roomId == null ? List.of() : loadSeats(libraryId, roomId);
        return new SeatMapResponse(floors, rooms, roomId, seats);
    }

    private List<RoomSeatSummary> loadRooms(UUID libraryId) {
        String sql = SEAT_STATE_CTE + """
                select r.id as room_id, f.id as floor_id, f.name as floor_name, f.floor_number,
                       r.name as room_name,
                       count(seat.id) as total_seats,
                       count(seat.id) filter (where seat.operational_status = 'AVAILABLE') as available_seats,
                       count(seat.id) filter (where seat.operational_status = 'ASSIGNED') as assigned_seats,
                       count(seat.id) filter (where seat.operational_status = 'OCCUPIED') as occupied_seats,
                       count(seat.id) filter (where seat.operational_status in ('INACTIVE', 'MAINTENANCE'))
                           as unavailable_seats
                from rooms r
                join library_floors f on f.id = r.floor_id and f.library_id = r.library_id
                left join seat_state seat on seat.room_id = r.id
                where r.library_id = ? and r.status = 'ACTIVE' and f.status = 'ACTIVE'
                """ +
                """
                group by r.id, f.id, f.name, f.floor_number, r.name
                order by f.floor_number, r.name
                """;
        return jdbcTemplate.query(sql, ROOM_MAPPER, libraryId, libraryId);
    }

    private List<FloorSeatSummary> loadFloors(UUID libraryId, List<RoomSeatSummary> rooms) {
        List<FloorSeatSummary> floors = jdbcTemplate.query(
                """
                        select id, floor_number, name
                        from library_floors
                        where library_id = ? and status = 'ACTIVE'
                        order by floor_number
                        """,
                (rs, rowNum) -> new FloorSeatSummary(
                        rs.getObject("id", UUID.class), rs.getInt("floor_number"), rs.getString("name"),
                        0, 0, 0, 0, 0, 0
                ),
                libraryId
        );
        Map<UUID, List<RoomSeatSummary>> roomsByFloor = new LinkedHashMap<>();
        rooms.forEach(room -> roomsByFloor.computeIfAbsent(room.floorId(), ignored -> new ArrayList<>()).add(room));
        return floors.stream().map(floor -> {
            List<RoomSeatSummary> floorRooms = roomsByFloor.getOrDefault(floor.id(), List.of());
            return new FloorSeatSummary(
                    floor.id(), floor.floorNumber(), floor.name(), floorRooms.size(),
                    floorRooms.stream().mapToLong(RoomSeatSummary::totalSeats).sum(),
                    floorRooms.stream().mapToLong(RoomSeatSummary::availableSeats).sum(),
                    floorRooms.stream().mapToLong(RoomSeatSummary::assignedSeats).sum(),
                    floorRooms.stream().mapToLong(RoomSeatSummary::occupiedSeats).sum(),
                    floorRooms.stream().mapToLong(RoomSeatSummary::unavailableSeats).sum()
            );
        }).toList();
    }

    private List<SeatMapSeat> loadSeats(UUID libraryId, UUID roomId) {
        Room room = roomService.requireRoom(libraryId, roomId);
        if (room.getStatus() != com.librarymanagement.room.FacilityStatus.ACTIVE) {
            throw new ApiException("Room is inactive.", ErrorCode.CONFLICT);
        }
        return jdbcTemplate.query(SEAT_STATE_CTE + """
                        select id, seat_number, seat_type, seat_status, operational_status, description,
                               row_label, block_number, column_number, candidate_id, candidate_name,
                               candidate_code, allocated_at, subscription_status, subscription_expires_at,
                               checked_in_at, attendance_status
                        from seat_state
                        where room_id = ?
                        order by row_label nulls last, block_number nulls last, column_number nulls last, seat_number
                        """,
                SeatMapService::mapSeat,
                libraryId, roomId
        );
    }

    private static SeatMapSeat mapSeat(ResultSet rs, int rowNum) throws SQLException {
        return new SeatMapSeat(
                rs.getObject("id", UUID.class),
                rs.getString("seat_number"),
                rs.getString("seat_type"),
                SeatStatus.valueOf(rs.getString("seat_status")),
                rs.getString("operational_status"),
                rs.getString("description"),
                rs.getString("row_label"),
                (Integer) rs.getObject("block_number"),
                (Integer) rs.getObject("column_number"),
                rs.getObject("candidate_id", UUID.class),
                rs.getString("candidate_name"),
                rs.getString("candidate_code"),
                instant(rs, "allocated_at"),
                rs.getString("subscription_status"),
                instant(rs, "subscription_expires_at"),
                instant(rs, "checked_in_at"),
                rs.getString("attendance_status")
        );
    }

    private static java.time.Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
