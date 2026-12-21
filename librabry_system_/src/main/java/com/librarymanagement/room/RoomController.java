package com.librarymanagement.room;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.common.response.PaginatedResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/libraries/{libraryId}")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping("/floors")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<FloorResponse> createFloor(
            @PathVariable UUID libraryId,
            @Valid @RequestBody FloorRequest request
    ) {
        return ApiResponse.success("Floor created successfully.", roomService.createFloor(libraryId, request));
    }

    @GetMapping("/floors")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<List<FloorResponse>> floors(@PathVariable UUID libraryId) {
        return ApiResponse.success(roomService.floors(libraryId));
    }

    @PutMapping("/floors/{floorId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<FloorResponse> updateFloor(
            @PathVariable UUID libraryId,
            @PathVariable UUID floorId,
            @Valid @RequestBody FloorRequest request
    ) {
        return ApiResponse.success(
                "Floor updated successfully.",
                roomService.updateFloor(libraryId, floorId, request)
        );
    }

    @DeleteMapping("/floors/{floorId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<FloorResponse> deactivateFloor(
            @PathVariable UUID libraryId,
            @PathVariable UUID floorId
    ) {
        return ApiResponse.success("Floor deactivated.", roomService.deactivateFloor(libraryId, floorId));
    }

    @PostMapping("/rooms")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<RoomResponse> createRoom(
            @PathVariable UUID libraryId,
            @Valid @RequestBody RoomRequest request
    ) {
        return ApiResponse.success("Room created successfully.", roomService.createRoom(libraryId, request));
    }

    @GetMapping("/rooms")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST')")
    public ApiResponse<PaginatedResponse<RoomResponse>> searchRooms(
            @PathVariable UUID libraryId,
            @RequestParam(required = false) UUID floorId,
            @RequestParam(required = false) FacilityStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.ASC, "name")
        );
        return ApiResponse.success(roomService.searchRooms(libraryId, floorId, status, q, pageable));
    }

    @PutMapping("/rooms/{roomId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<RoomResponse> updateRoom(
            @PathVariable UUID libraryId,
            @PathVariable UUID roomId,
            @Valid @RequestBody RoomRequest request
    ) {
        return ApiResponse.success(
                "Room updated successfully.",
                roomService.updateRoom(libraryId, roomId, request)
        );
    }

    @DeleteMapping("/rooms/{roomId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<RoomResponse> deactivateRoom(
            @PathVariable UUID libraryId,
            @PathVariable UUID roomId
    ) {
        return ApiResponse.success("Room deactivated.", roomService.deactivateRoom(libraryId, roomId));
    }
}
