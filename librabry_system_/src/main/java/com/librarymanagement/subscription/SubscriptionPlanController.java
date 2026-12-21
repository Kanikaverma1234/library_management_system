package com.librarymanagement.subscription;

import com.librarymanagement.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class SubscriptionPlanController {

    private final SubscriptionPlanService planService;

    public SubscriptionPlanController(SubscriptionPlanService planService) {
        this.planService = planService;
    }

    @PostMapping("/api/subscription-plans")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<SubscriptionPlanResponse> createGlobal(@Valid @RequestBody SubscriptionPlanRequest request) {
        return ApiResponse.success("Global plan created.", planService.createGlobal(request));
    }

    @GetMapping("/api/subscription-plans")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<SubscriptionPlanResponse>> globalPlans() {
        return ApiResponse.success(planService.globalPlans());
    }

    @GetMapping("/api/subscription-plans/manage")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<SubscriptionPlanResponse>> allGlobalPlans() {
        return ApiResponse.success(planService.allGlobalPlans());
    }

    @PutMapping("/api/subscription-plans/{planId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<SubscriptionPlanResponse> updateGlobal(
            @PathVariable UUID planId,
            @Valid @RequestBody SubscriptionPlanRequest request
    ) {
        return ApiResponse.success("Global plan updated.", planService.updateGlobal(planId, request));
    }

    @GetMapping("/api/libraries/{libraryId}/subscription-plans")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'ACCOUNTANT')")
    public ApiResponse<List<SubscriptionPlanResponse>> available(@PathVariable UUID libraryId) {
        return ApiResponse.success(planService.available(libraryId));
    }

    @GetMapping("/api/libraries/{libraryId}/subscription-plans/manage")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<List<SubscriptionPlanResponse>> allLibraryPlans(@PathVariable UUID libraryId) {
        return ApiResponse.success(planService.allLibraryPlans(libraryId));
    }

    @PostMapping("/api/libraries/{libraryId}/subscription-plans")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionPlanResponse> createForLibrary(
            @PathVariable UUID libraryId,
            @Valid @RequestBody SubscriptionPlanRequest request
    ) {
        return ApiResponse.success("Library plan created.", planService.createForLibrary(libraryId, request));
    }

    @PutMapping("/api/libraries/{libraryId}/subscription-plans/{planId}")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionPlanResponse> updateForLibrary(
            @PathVariable UUID libraryId,
            @PathVariable UUID planId,
            @Valid @RequestBody SubscriptionPlanRequest request
    ) {
        return ApiResponse.success("Library plan updated.", planService.update(libraryId, planId, request));
    }
}
