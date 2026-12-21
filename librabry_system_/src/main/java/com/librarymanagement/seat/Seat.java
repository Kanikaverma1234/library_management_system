package com.librarymanagement.seat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

@Entity
@Table(name = "seats")
public class Seat {

    @Id
    private UUID id;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "room_id", nullable = false)
    private UUID roomId;

    @Column(name = "seat_number", nullable = false, length = 50)
    private String seatNumber;

    @Column(name = "seat_type", nullable = false, length = 50)
    private String seatType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SeatStatus status;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "row_label", length = 20)
    private String rowLabel;

    @Column(name = "block_number")
    private Integer blockNumber;

    @Column(name = "column_number")
    private Integer columnNumber;

    protected Seat() {
    }

    public static Seat create(UUID libraryId, UUID roomId, String seatNumber, String seatType, String description) {
        return create(libraryId, roomId, seatNumber, seatType, description, null, null, null);
    }

    public static Seat create(
            UUID libraryId, UUID roomId, String seatNumber, String seatType, String description,
            String rowLabel, Integer blockNumber, Integer columnNumber
    ) {
        Seat seat = new Seat();
        seat.id = UUID.randomUUID();
        seat.libraryId = libraryId;
        seat.roomId = roomId;
        seat.seatNumber = seatNumber;
        seat.seatType = seatType;
        seat.status = SeatStatus.AVAILABLE;
        seat.description = description;
        seat.rowLabel = rowLabel;
        seat.blockNumber = blockNumber;
        seat.columnNumber = columnNumber;
        return seat;
    }

    public void update(String seatNumber, String seatType, SeatStatus status, String description) {
        update(seatNumber, seatType, status, description, rowLabel, blockNumber, columnNumber);
    }

    public void update(
            String seatNumber, String seatType, SeatStatus status, String description,
            String rowLabel, Integer blockNumber, Integer columnNumber
    ) {
        this.seatNumber = seatNumber;
        this.seatType = seatType;
        if (status != null) {
            this.status = status;
        }
        this.description = description;
        this.rowLabel = rowLabel;
        this.blockNumber = blockNumber;
        this.columnNumber = columnNumber;
    }

    public void deactivate() {
        status = SeatStatus.INACTIVE;
    }

    public void markOccupied() {
        status = SeatStatus.OCCUPIED;
    }

    public void markAvailable() {
        if (status == SeatStatus.OCCUPIED) {
            status = SeatStatus.AVAILABLE;
        }
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getRoomId() { return roomId; }
    public String getSeatNumber() { return seatNumber; }
    public String getSeatType() { return seatType; }
    public SeatStatus getStatus() { return status; }
    public String getDescription() { return description; }
    public String getRowLabel() { return rowLabel; }
    public Integer getBlockNumber() { return blockNumber; }
    public Integer getColumnNumber() { return columnNumber; }
}
