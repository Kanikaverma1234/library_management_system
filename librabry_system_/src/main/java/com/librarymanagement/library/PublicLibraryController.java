package com.librarymanagement.library;

import com.librarymanagement.common.response.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/library")
public class PublicLibraryController {

    private final LibraryService libraryService;

    public PublicLibraryController(LibraryService libraryService) {
        this.libraryService = libraryService;
    }

    @GetMapping
    public ApiResponse<PublicLibraryDetailsResponse> getDetails() {
        return ApiResponse.success(libraryService.getPublicDetails());
    }
}
