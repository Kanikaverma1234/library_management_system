package com.librarymanagement.subscription;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.candidate.CandidateStatus;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Service
public class SubscriptionService {

    private static final long GRACE_SECONDS = 3 * 24 * 60 * 60L;

    private final CandidateRepository candidateRepository;
    private final CandidateSubscriptionRepository subscriptionRepository;
    private final CandidateTrialRepository trialRepository;
    private final SubscriptionEventRepository eventRepository;
    private final SubscriptionPlanService planService;
    private final LibraryService libraryService;
    private final LibraryAccessService accessService;
    private final AuditService auditService;

    public SubscriptionService(
            CandidateRepository candidateRepository,
            CandidateSubscriptionRepository subscriptionRepository,
            CandidateTrialRepository trialRepository,
            SubscriptionEventRepository eventRepository,
            SubscriptionPlanService planService,
            LibraryService libraryService,
            LibraryAccessService accessService,
            AuditService auditService
    ) {
        this.candidateRepository = candidateRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.trialRepository = trialRepository;
        this.eventRepository = eventRepository;
        this.planService = planService;
        this.libraryService = libraryService;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    @Transactional
    public SubscriptionResponse activate(UUID libraryId, UUID candidateId, UUID planId) {
        Instant now = Instant.now();
        Candidate candidate = lockCandidate(libraryId, candidateId);
        requireActiveCandidate(candidate);
        libraryService.requireActiveLibrary(libraryId);
        CandidateSubscription current = normalizeCurrent(candidateId, now);
        if (current != null) {
            throw new ApiException("Candidate already has an active or grace-period subscription.", ErrorCode.CONFLICT);
        }
        SubscriptionPlan plan = planService.requireActivePlan(planId, libraryId);
        CandidateSubscription subscription = subscriptionRepository.save(
                CandidateSubscription.activate(candidateId, libraryId, plan, now)
        );
        record(subscription, "ACTIVATED", null, subscription.getExpiresAt(), null);
        return SubscriptionResponse.from(subscription);
    }

    @Transactional
    public SubscriptionResponse renew(UUID libraryId, UUID candidateId, UUID planId) {
        Instant now = Instant.now();
        Candidate candidate = lockCandidate(libraryId, candidateId);
        requireActiveCandidate(candidate);
        libraryService.requireActiveLibrary(libraryId);
        CandidateSubscription current = normalizeCurrent(candidateId, now);
        SubscriptionPlan plan = planService.requireActivePlan(planId, libraryId);
        if (current == null) {
            CandidateSubscription renewed = subscriptionRepository.save(
                    CandidateSubscription.activate(candidateId, libraryId, plan, now)
            );
            record(renewed, "RENEWED", null, renewed.getExpiresAt(), "New subscription term.");
            return SubscriptionResponse.from(renewed);
        }
        Instant previousExpiry = current.extend(plan, now);
        record(current, "RENEWED", previousExpiry, current.getExpiresAt(), null);
        return SubscriptionResponse.from(current);
    }

    @Transactional
    public SubscriptionResponse extend(UUID libraryId, UUID candidateId, int days) {
        if (days < 1) {
            throw new ApiException("Extension must be at least one day.", ErrorCode.VALIDATION_ERROR);
        }
        Instant now = Instant.now();
        lockCandidate(libraryId, candidateId);
        CandidateSubscription current = normalizeCurrent(candidateId, now);
        if (current == null) {
            throw new ApiException("No eligible subscription exists to extend.", ErrorCode.CONFLICT);
        }
        Instant previousExpiry = current.extend(days, now);
        record(current, "EXTENDED", previousExpiry, current.getExpiresAt(), "Added " + days + " days.");
        return SubscriptionResponse.from(current);
    }

    @Transactional
    public SubscriptionResponse cancel(UUID libraryId, UUID candidateId) {
        lockCandidate(libraryId, candidateId);
        CandidateSubscription current = normalizeCurrent(candidateId, Instant.now());
        if (current == null) {
            throw new ApiException("No current subscription exists to cancel.", ErrorCode.NOT_FOUND);
        }
        Instant previousExpiry = current.getExpiresAt();
        current.setStatus(SubscriptionStatus.CANCELLED);
        record(current, "CANCELLED", previousExpiry, previousExpiry, null);
        return SubscriptionResponse.from(current);
    }

    @Transactional
    public SubscriptionResponse current(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        CandidateSubscription current = normalizeCurrent(candidateId, Instant.now());
        if (current == null || !current.getLibraryId().equals(libraryId)) {
            throw new ApiException("Current subscription not found.", ErrorCode.NOT_FOUND);
        }
        return SubscriptionResponse.from(current);
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> history(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        return subscriptionRepository.findByCandidateIdOrderByStartsAtDesc(candidateId)
                .stream().map(SubscriptionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionEventResponse> eventHistory(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        return subscriptionRepository.findByCandidateIdOrderByStartsAtDesc(candidateId).stream()
                .flatMap(subscription -> eventRepository
                        .findBySubscriptionIdOrderByCreatedAtDesc(subscription.getId()).stream())
                .map(SubscriptionEventResponse::from)
                .toList();
    }

    @Transactional
    public SubscriptionResponse currentForAuthenticatedCandidate() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return current(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> historyForAuthenticatedCandidate() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return history(candidate.getLibraryId(), candidate.getId());
    }

    @Transactional(readOnly = true)
    public TrialResponse trialForAuthenticatedCandidate() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return trialRepository.findTrialByCandidateId(candidate.getId())
                .map(TrialResponse::from)
                .orElseThrow(() -> new ApiException("Candidate trial not found.", ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public TrialResponse trial(UUID libraryId, UUID candidateId) {
        requireCandidate(libraryId, candidateId);
        return trialRepository.findTrialByCandidateId(candidateId)
                .map(TrialResponse::from)
                .orElseThrow(() -> new ApiException("Candidate trial not found.", ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public boolean isEligible(UUID libraryId, UUID candidateId, Instant now) {
        Candidate candidate = candidateRepository.findByIdAndLibraryId(candidateId, libraryId).orElse(null);
        if (candidate == null || candidate.getStatus() != CandidateStatus.ACTIVE) {
            return false;
        }
        var library = libraryService.requireLibrary(libraryId);
        if (library.getStatus() != com.librarymanagement.library.LibraryStatus.ACTIVE) {
            return false;
        }
        boolean trialEligible = trialRepository.findTrialByCandidateId(candidateId)
                .filter(t -> t.getStartedAt().compareTo(now) <= 0 && now.isBefore(t.getExpiresAt()))
                .isPresent();
        if (trialEligible) {
            return true;
        }
        return subscriptionRepository.findCurrent(candidateId)
                .filter(s -> s.getStartsAt().compareTo(now) <= 0
                        && now.isBefore(s.getExpiresAt().plusSeconds(GRACE_SECONDS)))
                .isPresent();
    }

    @Transactional
    public void updateExpiredStatuses() {
        Instant now = Instant.now();
        for (CandidateSubscription subscription : subscriptionRepository.findSubscriptionsToMoveToGrace(now)) {
            subscription.setStatus(SubscriptionStatus.GRACE);
            record(subscription, "EXPIRED", subscription.getExpiresAt(), subscription.getExpiresAt(),
                    "Paid subscription entered its three-day grace period.");
        }
        for (CandidateSubscription subscription :
                subscriptionRepository.findSubscriptionsPastGrace(now.minusSeconds(GRACE_SECONDS))) {
            subscription.setStatus(SubscriptionStatus.EXPIRED);
            record(subscription, "EXPIRED", subscription.getExpiresAt(), subscription.getExpiresAt(),
                    "Grace period ended.");
        }
        for (CandidateTrial trial : trialRepository.findByStatusAndExpiresAtLessThanEqual(TrialStatus.ACTIVE, now)) {
            trial.expire();
        }
    }

    @Transactional
    public CandidateSubscription normalizeCurrent(UUID candidateId, Instant now) {
        CandidateSubscription current = subscriptionRepository.lockCurrent(candidateId).orElse(null);
        if (current == null) {
            return null;
        }
        if (!now.isBefore(current.getExpiresAt().plusSeconds(GRACE_SECONDS))) {
            current.setStatus(SubscriptionStatus.EXPIRED);
            record(current, "EXPIRED", current.getExpiresAt(), current.getExpiresAt(), "Grace period ended.");
            return null;
        }
        if (!now.isBefore(current.getExpiresAt()) && current.getStatus() == SubscriptionStatus.ACTIVE) {
            current.setStatus(SubscriptionStatus.GRACE);
            record(current, "EXPIRED", current.getExpiresAt(), current.getExpiresAt(),
                    "Paid subscription entered its three-day grace period.");
        }
        return current;
    }

    private Candidate lockCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private Candidate requireCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found.", ErrorCode.NOT_FOUND));
    }

    private void requireActiveCandidate(Candidate candidate) {
        if (candidate.getStatus() != CandidateStatus.ACTIVE) {
            throw new ApiException("Candidate is not active.", ErrorCode.CONFLICT);
        }
    }

    private void record(
            CandidateSubscription subscription, String type, Instant previousExpiry,
            Instant newExpiry, String details
    ) {
        UUID actorId = SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken
                ? accessService.currentUserId() : null;
        eventRepository.save(SubscriptionEvent.create(
                subscription.getId(), type, previousExpiry, newExpiry,
                details, actorId
        ));
        auditService.record("SUBSCRIPTION", subscription.getId(), subscription.getLibraryId(), type,
                details == null ? "Subscription lifecycle updated." : details);
    }
}
