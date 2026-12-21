package com.librarymanagement.subscription;

import com.librarymanagement.common.response.ApiResponse;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.security.LibraryAccessService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final CandidateRepository candidateRepository;
    private final LibraryAccessService accessService;

    public SubscriptionController(
            SubscriptionService subscriptionService,
            CandidateRepository candidateRepository,
            LibraryAccessService accessService
    ) {
        this.subscriptionService = subscriptionService;
        this.candidateRepository = candidateRepository;
        this.accessService = accessService;
    }

    @PostMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionResponse> activate(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody SubscriptionActivationRequest request
    ) {
        return ApiResponse.success(
                "Subscription activated.",
                subscriptionService.activate(libraryId, candidateId, request.planId())
        );
    }

    @PostMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/renew")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionResponse> renew(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody SubscriptionActivationRequest request
    ) {
        return ApiResponse.success(
                "Subscription renewed.",
                subscriptionService.renew(libraryId, candidateId, request.planId())
        );
    }

    @PostMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/extend")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionResponse> extend(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId,
            @Valid @RequestBody SubscriptionExtensionRequest request
    ) {
        return ApiResponse.success(
                "Subscription extended.",
                subscriptionService.extend(libraryId, candidateId, request.additionalDays())
        );
    }

    @PostMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/cancel")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN')")
    public ApiResponse<SubscriptionResponse> cancel(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success("Subscription cancelled.", subscriptionService.cancel(libraryId, candidateId));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/current")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<SubscriptionResponse> current(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(subscriptionService.current(libraryId, candidateId));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/history")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<List<SubscriptionResponse>> history(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(subscriptionService.history(libraryId, candidateId));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/subscriptions/events")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'ACCOUNTANT')")
    public ApiResponse<List<SubscriptionEventResponse>> events(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(subscriptionService.eventHistory(libraryId, candidateId));
    }

    @GetMapping("/api/libraries/{libraryId}/candidates/{candidateId}/trial")
    @PreAuthorize("@libraryAccess.canAccess(#libraryId) and hasAnyRole('SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST', 'ACCOUNTANT')")
    public ApiResponse<TrialResponse> trial(
            @PathVariable UUID libraryId,
            @PathVariable UUID candidateId
    ) {
        return ApiResponse.success(subscriptionService.trial(libraryId, candidateId));
    }

    @GetMapping("/api/candidates/me/subscriptions/current")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<SubscriptionResponse> currentForCandidate() {
        return ApiResponse.success(subscriptionService.currentForAuthenticatedCandidate());
    }

    @GetMapping("/api/candidates/me/subscriptions/history")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<List<SubscriptionResponse>> historyForCandidate() {
        return ApiResponse.success(subscriptionService.historyForAuthenticatedCandidate());
    }

    @GetMapping("/api/candidates/me/trial")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<TrialResponse> trialForCandidate() {
        return ApiResponse.success(subscriptionService.trialForAuthenticatedCandidate());
    }
}
