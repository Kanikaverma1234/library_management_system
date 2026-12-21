package com.librarymanagement.subscription;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryService;
import com.librarymanagement.security.LibraryAccessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SubscriptionServiceTest {

    private CandidateRepository candidateRepository;
    private CandidateSubscriptionRepository subscriptionRepository;
    private CandidateTrialRepository trialRepository;
    private SubscriptionEventRepository eventRepository;
    private SubscriptionPlanService planService;
    private LibraryService libraryService;
    private LibraryAccessService accessService;
    private SubscriptionService service;

    @BeforeEach
    void setUp() {
        candidateRepository = mock(CandidateRepository.class);
        subscriptionRepository = mock(CandidateSubscriptionRepository.class);
        trialRepository = mock(CandidateTrialRepository.class);
        eventRepository = mock(SubscriptionEventRepository.class);
        planService = mock(SubscriptionPlanService.class);
        libraryService = mock(LibraryService.class);
        accessService = mock(LibraryAccessService.class);
        service = new SubscriptionService(
                candidateRepository, subscriptionRepository, trialRepository, eventRepository,
                planService, libraryService, accessService, mock(AuditService.class)
        );
    }

    @Test
    void activatesSubscriptionAndCreatesHistoryEvent() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, candidateId);
        SubscriptionPlan plan = SubscriptionPlan.create(
                null, "Monthly", 30, new BigDecimal("100.00"), null
        );
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionRepository.lockCurrent(candidateId)).thenReturn(Optional.empty());
        when(planService.requireActivePlan(planId, libraryId)).thenReturn(plan);
        when(subscriptionRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(accessService.currentUserId()).thenReturn(actorId);
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(activeLibrary());

        SubscriptionResponse response = service.activate(libraryId, candidateId, planId);

        assertEquals(SubscriptionStatus.ACTIVE, response.status());
        assertEquals(30, response.durationDays());
        verify(eventRepository).save(any(SubscriptionEvent.class));
    }

    @Test
    void renewalExtendsCurrentSubscriptionAndPreservesAnEvent() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        SubscriptionPlan plan = SubscriptionPlan.create(
                null, "Weekly", 7, new BigDecimal("25.00"), null
        );
        CandidateSubscription current = CandidateSubscription.activate(
                candidateId, libraryId,
                SubscriptionPlan.create(null, "Daily", 1, BigDecimal.ZERO, null),
                Instant.now()
        );
        Instant before = current.getExpiresAt();
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId))
                .thenReturn(Optional.of(candidate(libraryId, candidateId)));
        when(subscriptionRepository.lockCurrent(candidateId)).thenReturn(Optional.of(current));
        when(planService.requireActivePlan(planId, libraryId)).thenReturn(plan);
        when(accessService.currentUserId()).thenReturn(actorId);
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(activeLibrary());

        SubscriptionResponse response = service.renew(libraryId, candidateId, planId);

        assertEquals(8, response.durationDays());
        assertTrue(response.expiresAt().isAfter(before));
        assertEquals(new BigDecimal("25.00"), current.getPriceSnapshot());
        verify(eventRepository).save(any(SubscriptionEvent.class));
    }

    @Test
    void paidSubscriptionRemainsEligibleThroughGraceButNotAfter() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, candidateId);
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        CandidateSubscription subscription = CandidateSubscription.activate(
                candidateId, libraryId,
                SubscriptionPlan.create(null, "Daily", 1, BigDecimal.ZERO, null),
                now.minusSeconds(24 * 60 * 60)
        );
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(libraryService.requireLibrary(libraryId)).thenReturn(activeLibrary());
        when(trialRepository.findTrialByCandidateId(candidateId)).thenReturn(Optional.empty());
        when(subscriptionRepository.findCurrent(candidateId)).thenReturn(Optional.of(subscription));

        assertTrue(service.isEligible(libraryId, candidateId, subscription.getExpiresAt()
                .plusSeconds(3 * 24 * 60 * 60L - 1)));
        assertFalse(service.isEligible(libraryId, candidateId, subscription.getExpiresAt()
                .plusSeconds(3 * 24 * 60 * 60L)));
    }

    @Test
    void subscriptionFinancialTotalsTrackPaymentsAndRefunds() {
        UUID candidateId = UUID.randomUUID();
        UUID libraryId = UUID.randomUUID();
        CandidateSubscription subscription = CandidateSubscription.activate(
                candidateId,
                libraryId,
                SubscriptionPlan.create(null, "Monthly", 30, new BigDecimal("100.00"), null),
                Instant.now()
        );

        subscription.recordPayment(new BigDecimal("60.00"));
        assertEquals(new BigDecimal("60.00"), subscription.getAmountPaid());
        assertEquals(new BigDecimal("40.00"), subscription.getRemainingBalance());
        assertEquals("PARTIALLY_PAID", subscription.getPaymentStatus());

        subscription.recordRefund(new BigDecimal("10.00"));
        assertEquals(new BigDecimal("50.00"), subscription.getRemainingBalance());
        assertEquals("PARTIALLY_REFUNDED", subscription.getPaymentStatus());

        subscription.recordPayment(new BigDecimal("50.00"));
        assertEquals(BigDecimal.ZERO.setScale(2), subscription.getRemainingBalance());
    }

    @Test
    void expiredSubscriptionCannotProvideLibraryAccess() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, candidateId);
        Instant now = Instant.parse("2026-01-10T00:00:00Z");
        CandidateSubscription subscription = CandidateSubscription.activate(
                candidateId, libraryId,
                SubscriptionPlan.create(null, "Daily", 1, BigDecimal.ZERO, null),
                now.minusSeconds(5 * 24 * 60 * 60L)
        );
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(libraryService.requireLibrary(libraryId)).thenReturn(activeLibrary());
        when(trialRepository.findTrialByCandidateId(candidateId)).thenReturn(Optional.empty());
        when(subscriptionRepository.findCurrent(candidateId)).thenReturn(Optional.of(subscription));

        assertFalse(service.isEligible(libraryId, candidateId, now));
    }

    @Test
    void trialGrantsAccessForFortyEightHoursAndNoLonger() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        Candidate candidate = candidate(libraryId, candidateId);
        Instant start = Instant.parse("2026-01-01T10:00:00Z");
        CandidateTrial trial = CandidateTrial.start(candidateId, libraryId, start);
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(libraryService.requireLibrary(libraryId)).thenReturn(activeLibrary());
        when(trialRepository.findTrialByCandidateId(candidateId)).thenReturn(Optional.of(trial));
        when(subscriptionRepository.findCurrent(candidateId)).thenReturn(Optional.empty());

        assertTrue(service.isEligible(libraryId, candidateId, trial.getExpiresAt().minusNanos(1)));
        assertFalse(service.isEligible(libraryId, candidateId, trial.getExpiresAt()));
    }

    @Test
    void doesNotAllowActivationWhenCurrentSubscriptionExists() {
        UUID libraryId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        when(candidateRepository.lockByIdAndLibraryId(candidateId, libraryId))
                .thenReturn(Optional.of(candidate(libraryId, candidateId)));
        when(subscriptionRepository.lockCurrent(candidateId))
                .thenReturn(Optional.of(CandidateSubscription.activate(
                        candidateId, libraryId,
                        SubscriptionPlan.create(null, "Daily", 1, BigDecimal.ZERO, null),
                        Instant.now()
                )));
        when(libraryService.requireActiveLibrary(libraryId)).thenReturn(activeLibrary());

        assertThrows(ApiException.class, () -> service.activate(libraryId, candidateId, UUID.randomUUID()));
        verifyNoInteractions(planService);
    }

    @Test
    void expiryTransitionsSubscriptionToGraceAndWritesHistory() {
        CandidateSubscription subscription = CandidateSubscription.activate(
                UUID.randomUUID(), UUID.randomUUID(),
                SubscriptionPlan.create(null, "Daily", 1, BigDecimal.ZERO, null),
                Instant.now().minusSeconds(2 * 24 * 60 * 60L)
        );
        when(subscriptionRepository.findSubscriptionsToMoveToGrace(any())).thenReturn(java.util.List.of(subscription));
        when(subscriptionRepository.findSubscriptionsPastGrace(any())).thenReturn(java.util.List.of());
        when(trialRepository.findAll()).thenReturn(java.util.List.of());

        service.updateExpiredStatuses();

        assertEquals(SubscriptionStatus.GRACE, subscription.getStatus());
        verify(eventRepository).save(any(SubscriptionEvent.class));
    }

    private Candidate candidate(UUID libraryId, UUID candidateId) {
        return Candidate.create(
                libraryId, UUID.randomUUID(), "CANDIDATE-1", "Reader", "reader@example.test",
                "123456789", "Address", null, null, null, LocalDateTime.now()
        );
    }

    private Library activeLibrary() {
        return Library.create("LIB", "Library", null, null, null, null, null, "Asia/Kolkata");
    }
}
