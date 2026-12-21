package com.librarymanagement.users;

import com.librarymanagement.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
public class UserAdministrationController {

    private final UserAdministrationService userAdministrationService;

    public UserAdministrationController(UserAdministrationService userAdministrationService) {
        this.userAdministrationService = userAdministrationService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<UserSummaryResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.success("User created successfully.", userAdministrationService.createUser(request));
    }

    @PutMapping("/{userId}/roles")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<UserSummaryResponse> replaceRoles(
            @PathVariable java.util.UUID userId,
            @Valid @RequestBody UpdateUserRolesRequest request
    ) {
        return ApiResponse.success(
                "User roles updated successfully.",
                userAdministrationService.replaceRoles(userId, request.roles())
        );
    }
}
