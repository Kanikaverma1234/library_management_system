package com.librarymanagement.library;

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

import java.util.UUID;

@RestController
@RequestMapping("/api/libraries")
public class LibraryController {

    private final LibraryService libraryService;

    public LibraryController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @PostMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<LibraryResponse> create(@Valid @RequestBody LibraryRequest request) {
        return ApiResponse.success("Library created successfully.", libraryService.create(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<PaginatedResponse<LibraryResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) LibraryStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.clamp(size, 1, 100),
                Sort.by(Sort.Direction.ASC, "name")
        );
        return ApiResponse.success(libraryService.search(q, status, pageable));
    }

    @GetMapping("/{libraryId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId)")
    public ApiResponse<LibraryResponse> get(@PathVariable UUID libraryId) {
        return ApiResponse.success(libraryService.get(libraryId));
    }

    @PutMapping("/{libraryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<LibraryResponse> update(
            @PathVariable UUID libraryId,
            @Valid @RequestBody LibraryRequest request
    ) {
        return ApiResponse.success("Library updated successfully.", libraryService.update(libraryId, request));
    }

    @DeleteMapping("/{libraryId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<LibraryResponse> deactivate(@PathVariable UUID libraryId) {
        return ApiResponse.success("Library deactivated.", libraryService.deactivate(libraryId));
    }
}
