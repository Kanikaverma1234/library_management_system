package com.librarymanagement.seat;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.common.response.PaginatedResponse;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.room.Room;
import com.librarymanagement.room.RoomService;
import com.librarymanagement.room.FacilityStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Service
public class SeatService {

    private final SeatRepository seatRepository;
    private final SeatAllocationRepository allocationRepository;
    private final RoomService roomService;
    private final LibraryService libraryService;
    private final AuditService auditService;

    public SeatService(
            SeatRepository seatRepository,
            SeatAllocationRepository allocationRepository,
            RoomService roomService,
            LibraryService libraryService,
            AuditService auditService
    ) {
        this.seatRepository = seatRepository;
        this.allocationRepository = allocationRepository;
        this.roomService = roomService;
        this.libraryService = libraryService;
        this.auditService = auditService;
    }

    @Transactional
    public SeatResponse create(UUID libraryId, UUID roomId, SeatRequest request) {
        requireActiveRoom(libraryId, roomId);
        validateLayout(request);
        String seatNumber = request.seatNumber().trim();
        String rowLabel = normalizeRow(request.rowLabel());
        ensureSeatNumberAvailable(roomId, seatNumber);
        ensureLayoutPositionAvailable(roomId, rowLabel, request.blockNumber(), request.columnNumber());
        try {
            Seat seat = seatRepository.saveAndFlush(Seat.create(
                    libraryId,
                    roomId,
                    seatNumber,
                    request.seatType().trim(),
                    LibraryService.normalize(request.description()),
                    rowLabel,
                    request.blockNumber(),
                    request.columnNumber()
            ));
            auditService.record("SEAT", seat.getId(), libraryId, "CREATED", "Library seat created.");
            return SeatResponse.from(seat);
        } catch (DataIntegrityViolationException exception) {
            throw duplicateSeatException();
        }
    }

    @Transactional
    public java.util.List<SeatResponse> createBulk(UUID libraryId, UUID roomId, SeatBulkRequest request) {
        requireActiveRoom(libraryId, roomId);
        Set<String> numbers = new HashSet<>();
        for (SeatRequest seat : request.seats()) {
            validateLayout(seat);
            if (!numbers.add(seat.seatNumber().trim().toLowerCase(Locale.ROOT))) {
                throw new ApiException("Seat numbers must be unique within the bulk request.", ErrorCode.DUPLICATE);
            }
            if (seat.status() != null && seat.status() != SeatStatus.AVAILABLE) {
                throw new ApiException("Bulk-created seats must start as available.", ErrorCode.VALIDATION_ERROR);
            }
        }
        try {
            java.util.List<Seat> created = seatRepository.saveAllAndFlush(request.seats().stream()
                    .map(seat -> Seat.create(
                            libraryId, roomId, seat.seatNumber().trim(), seat.seatType().trim(),
                            LibraryService.normalize(seat.description()), normalizeRow(seat.rowLabel()),
                            seat.blockNumber(), seat.columnNumber()
                    ))
                    .toList());
            created.forEach(seat -> auditService.record(
                    "SEAT", seat.getId(), libraryId, "CREATED", "Library seat created in bulk."
            ));
            return created.stream().map(SeatResponse::from).toList();
        } catch (DataIntegrityViolationException exception) {
            throw duplicateSeatException();
        }
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<SeatResponse> search(
            UUID libraryId, UUID roomId, SeatStatus status, String search, Pageable pageable
    ) {
        libraryService.requireLibrary(libraryId);
        if (roomId != null) {
            roomService.requireRoom(libraryId, roomId);
        }
        Page<Seat> result = seatRepository.search(
                libraryId, roomId, status, LibraryService.normalize(search), pageable
        );
        return new PaginatedResponse<>(
                result.getContent().stream().map(SeatResponse::from).toList(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public SeatResponse get(UUID libraryId, UUID seatId) {
        return SeatResponse.from(requireSeat(libraryId, seatId));
    }

    @Transactional
    public SeatResponse update(UUID libraryId, UUID seatId, SeatRequest request) {
        Seat seat = seatRepository.lockByIdAndLibraryId(seatId, libraryId)
                .orElseThrow(() -> new ApiException("Seat not found.", ErrorCode.NOT_FOUND));
        boolean allocated = allocationRepository.existsBySeatIdAndStatus(seatId, AllocationStatus.ACTIVE);
        if (request.status() == SeatStatus.OCCUPIED
                || (allocated && request.status() != null && request.status() != seat.getStatus())) {
            throw new ApiException("Seat status is controlled by active allocations.", ErrorCode.CONFLICT);
        }
        if (seat.getStatus() == SeatStatus.INACTIVE && request.status() != null
                && request.status() != SeatStatus.AVAILABLE) {
            throw new ApiException("An inactive seat can only be reactivated as available.", ErrorCode.CONFLICT);
        }
        if (request.status() == SeatStatus.AVAILABLE || request.status() == SeatStatus.OCCUPIED) {
            requireActiveRoom(libraryId, seat.getRoomId());
        }
        validateLayout(request);
        seat.update(
                request.seatNumber().trim(),
                request.seatType().trim(),
                request.status(),
                LibraryService.normalize(request.description()),
                request.rowLabel() == null ? seat.getRowLabel() : normalizeRow(request.rowLabel()),
                request.blockNumber() == null ? seat.getBlockNumber() : request.blockNumber(),
                request.columnNumber() == null ? seat.getColumnNumber() : request.columnNumber()
        );
        auditService.record("SEAT", seat.getId(), libraryId, "UPDATED", "Library seat updated.");
        return SeatResponse.from(seat);
    }

    @Transactional
    public SeatResponse deactivate(UUID libraryId, UUID seatId) {
        Seat seat = seatRepository.lockByIdAndLibraryId(seatId, libraryId)
                .orElseThrow(() -> new ApiException("Seat not found.", ErrorCode.NOT_FOUND));
        if (allocationRepository.existsBySeatIdAndStatus(seatId, AllocationStatus.ACTIVE)) {
            throw new ApiException("An allocated seat cannot be deactivated.", ErrorCode.CONFLICT);
        }
        seat.deactivate();
        auditService.record("SEAT", seat.getId(), libraryId, "DEACTIVATED", "Library seat deactivated.");
        return SeatResponse.from(seat);
    }

    private Seat requireSeat(UUID libraryId, UUID seatId) {
        return seatRepository.findByIdAndLibraryId(seatId, libraryId)
                .orElseThrow(() -> new ApiException("Seat not found.", ErrorCode.NOT_FOUND));
    }

    private void requireActiveRoom(UUID libraryId, UUID roomId) {
        libraryService.requireActiveLibrary(libraryId);
        Room room = roomService.requireRoom(libraryId, roomId);
        if (room.getStatus() != FacilityStatus.ACTIVE) {
            throw new ApiException("Cannot add seats to an inactive room.", ErrorCode.CONFLICT);
        }
    }

    private void ensureSeatNumberAvailable(UUID roomId, String seatNumber) {
        if (seatRepository.existsByRoomIdAndSeatNumberIgnoreCase(roomId, seatNumber)) {
            throw new ApiException(
                    "Seat number " + seatNumber + " already exists in this room. Choose another number.",
                    ErrorCode.DUPLICATE
            );
        }
    }

    private void ensureLayoutPositionAvailable(UUID roomId, String rowLabel, Integer blockNumber, Integer columnNumber) {
        if (rowLabel != null && seatRepository.existsByRoomIdAndRowLabelAndBlockNumberAndColumnNumber(
                roomId, rowLabel, blockNumber, columnNumber)) {
            throw new ApiException(
                    "That row, aisle block and position already has a seat. Choose a different position.",
                    ErrorCode.DUPLICATE
            );
        }
    }

    private ApiException duplicateSeatException() {
        return new ApiException(
                "A seat with this number or layout position already exists in this room. Refresh the room and choose a different number or position.",
                ErrorCode.DUPLICATE
        );
    }

    private String normalizeRow(String rowLabel) {
        String normalized = LibraryService.normalize(rowLabel);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private void validateLayout(SeatRequest request) {
        String rowLabel = normalizeRow(request.rowLabel());
        boolean hasAnyPosition = rowLabel != null
                || request.blockNumber() != null
                || request.columnNumber() != null;
        if (hasAnyPosition && (rowLabel == null || request.blockNumber() == null
                || request.columnNumber() == null)) {
            throw new ApiException("Provide row, block and column together for a positioned seat.",
                    ErrorCode.VALIDATION_ERROR);
        }
    }
}
