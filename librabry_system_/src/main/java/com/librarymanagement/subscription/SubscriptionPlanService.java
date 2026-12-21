package com.librarymanagement.subscription;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.library.LibraryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SubscriptionPlanService {

    private final SubscriptionPlanRepository planRepository;
    private final LibraryService libraryService;
    private final AuditService auditService;

    public SubscriptionPlanService(
            SubscriptionPlanRepository planRepository, LibraryService libraryService, AuditService auditService
    ) {
        this.planRepository = planRepository;
        this.libraryService = libraryService;
        this.auditService = auditService;
    }

    @Transactional
    public SubscriptionPlanResponse createGlobal(SubscriptionPlanRequest request) {
        ensureUnique(null, request.name());
        SubscriptionPlan plan = planRepository.save(toPlan(null, request));
        auditService.record("SUBSCRIPTION_PLAN", plan.getId(), null, "CREATED", "Global subscription plan created.");
        return SubscriptionPlanResponse.from(plan);
    }

    @Transactional
    public SubscriptionPlanResponse createForLibrary(UUID libraryId, SubscriptionPlanRequest request) {
        libraryService.requireActiveLibrary(libraryId);
        ensureUnique(libraryId, request.name());
        SubscriptionPlan plan = planRepository.save(toPlan(libraryId, request));
        auditService.record("SUBSCRIPTION_PLAN", plan.getId(), libraryId, "CREATED",
                "Library subscription plan created.");
        return SubscriptionPlanResponse.from(plan);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> available(UUID libraryId) {
        libraryService.requireLibrary(libraryId);
        List<SubscriptionPlan> plans = new ArrayList<>(
                planRepository.findByLibraryIdIsNullAndActiveTrueOrderByDurationDaysAsc()
        );
        plans.addAll(planRepository.findByLibraryIdAndActiveTrueOrderByDurationDaysAsc(libraryId));
        return plans.stream().map(SubscriptionPlanResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> globalPlans() {
        return planRepository.findByLibraryIdIsNullAndActiveTrueOrderByDurationDaysAsc()
                .stream().map(SubscriptionPlanResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> allGlobalPlans() {
        return planRepository.findByLibraryIdIsNullOrderByDurationDaysAsc()
                .stream().map(SubscriptionPlanResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> allLibraryPlans(UUID libraryId) {
        libraryService.requireLibrary(libraryId);
        return planRepository.findByLibraryIdOrderByDurationDaysAsc(libraryId)
                .stream().map(SubscriptionPlanResponse::from).toList();
    }

    @Transactional
    public SubscriptionPlanResponse update(UUID libraryId, UUID planId, SubscriptionPlanRequest request) {
        SubscriptionPlan plan = planRepository.findById(planId)
                .orElseThrow(() -> new ApiException("Subscription plan not found.", ErrorCode.NOT_FOUND));
        if (!java.util.Objects.equals(libraryId, plan.getLibraryId())) {
            throw new ApiException("Subscription plan is not managed by this library.", ErrorCode.FORBIDDEN);
        }
        ensureUniqueExcept(libraryId, request.name(), planId);
        plan.update(
                request.name().trim(),
                request.durationDays(),
                requirePrice(request.price()),
                LibraryService.normalize(request.description()),
                request.active()
        );
        auditService.record("SUBSCRIPTION_PLAN", plan.getId(), libraryId, "UPDATED",
                "Subscription plan configuration updated.");
        return SubscriptionPlanResponse.from(plan);
    }

    @Transactional
    public SubscriptionPlanResponse updateGlobal(UUID planId, SubscriptionPlanRequest request) {
        return update(null, planId, request);
    }

    @Transactional(readOnly = true)
    public SubscriptionPlan requireActivePlan(UUID planId, UUID libraryId) {
        SubscriptionPlan plan = planRepository.findByIdAndActiveTrue(planId)
                .orElseThrow(() -> new ApiException("Active subscription plan not found.", ErrorCode.NOT_FOUND));
        if (plan.getLibraryId() != null && !plan.getLibraryId().equals(libraryId)) {
            throw new ApiException("Subscription plan is not available to this library.", ErrorCode.FORBIDDEN);
        }
        return plan;
    }

    private SubscriptionPlan toPlan(UUID libraryId, SubscriptionPlanRequest request) {
        return SubscriptionPlan.create(
                libraryId,
                request.name().trim(),
                request.durationDays(),
                requirePrice(request.price()),
                LibraryService.normalize(request.description())
        );
    }

    private BigDecimal requirePrice(BigDecimal price) {
        if (price == null || price.signum() < 0) {
            throw new ApiException("Plan price must be zero or greater.", ErrorCode.VALIDATION_ERROR);
        }
        return price.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }

    private void ensureUnique(UUID libraryId, String name) {
        boolean exists = libraryId == null
                ? planRepository.existsByLibraryIdIsNullAndNameIgnoreCase(name.trim())
                : planRepository.existsByLibraryIdAndNameIgnoreCase(libraryId, name.trim());
        if (exists) {
            throw new ApiException("A plan with this name already exists in this scope.", ErrorCode.DUPLICATE);
        }
    }

    private void ensureUniqueExcept(UUID libraryId, String name, UUID planId) {
        boolean exists = libraryId == null
                ? planRepository.existsByLibraryIdIsNullAndNameIgnoreCaseAndIdNot(name.trim(), planId)
                : planRepository.existsByLibraryIdAndNameIgnoreCaseAndIdNot(libraryId, name.trim(), planId);
        if (exists) {
            throw new ApiException("A plan with this name already exists in this scope.", ErrorCode.DUPLICATE);
        }
    }
}
