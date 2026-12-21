package com.librarymanagement.payment;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryRepository;
import com.librarymanagement.library.LibraryStatus;
import com.librarymanagement.notification.NotificationService;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.CandidateSubscription;
import com.librarymanagement.subscription.CandidateSubscriptionRepository;
import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PaymentServiceTest {

    private final UUID libraryId = UUID.randomUUID();
    private final UUID candidateId = UUID.randomUUID();
    private final UUID subscriptionId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentRefundRepository refundRepository = mock(PaymentRefundRepository.class);
    private final CandidateRepository candidateRepository = mock(CandidateRepository.class);
    private final CandidateSubscriptionRepository subscriptionRepository =
            mock(CandidateSubscriptionRepository.class);
    private final LibraryRepository libraryRepository = mock(LibraryRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final LibraryAccessService accessService = mock(LibraryAccessService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    private PaymentService service;
    private User user;
    private Candidate candidate;
    private CandidateSubscription subscription;

    @BeforeEach
    void setUp() {
        service = new PaymentService(paymentRepository, refundRepository, candidateRepository,
                subscriptionRepository, libraryRepository, userRepository, accessService, jdbcTemplate,
                mock(AuditService.class), mock(NotificationService.class));
        user = mock(User.class);
        candidate = mock(Candidate.class);
        subscription = mock(CandidateSubscription.class);

        when(accessService.canAccess(libraryId)).thenReturn(true);
        when(accessService.currentUserId()).thenReturn(userId);
        when(accessService.isSuperAdmin()).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(user.getLibraryId()).thenReturn(libraryId);
        when(user.getId()).thenReturn(userId);
        when(user.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);

        Library library = mock(Library.class);
        when(library.getStatus()).thenReturn(LibraryStatus.ACTIVE);
        when(library.getTimezone()).thenReturn("Asia/Kolkata");
        when(libraryRepository.findById(libraryId)).thenReturn(Optional.of(library));
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        when(subscriptionRepository.lockByIdAndCandidateIdAndLibraryId(subscriptionId, candidateId, libraryId))
                .thenReturn(Optional.of(subscription));
        when(subscription.getId()).thenReturn(subscriptionId);
        when(subscription.getRemainingBalance()).thenReturn(new BigDecimal("100.00"));
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class))).thenReturn(1L);
    }

    @Test
    void recordsPaymentAndUpdatesSubscriptionBalance() {
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(paymentRepository.saveAndFlush(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PaymentResponse response = service.receive(
                libraryId, candidateId, subscriptionId, "key-1",
                new PaymentRequest(new BigDecimal("25.00"), PaymentMethod.UPI, "ref-1", "advance")
        );

        assertEquals("RCPT-0000000001", response.receiptNumber());
        assertEquals(PaymentStatus.SUCCESS, response.status());
        assertEquals(new BigDecimal("25.00"), response.amount());
        verify(subscription).recordPayment(new BigDecimal("25.00"));
        verify(paymentRepository).saveAndFlush(any(Payment.class));
    }

    @Test
    void returnsExistingPaymentForMatchingIdempotencyKey() {
        Payment existing = mock(Payment.class);
        when(paymentRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));
        when(existing.getLibraryId()).thenReturn(libraryId);
        when(existing.getCandidateId()).thenReturn(candidateId);
        when(existing.getSubscriptionId()).thenReturn(subscriptionId);
        when(existing.getAmount()).thenReturn(new BigDecimal("25.00"));
        when(existing.getPaymentMethod()).thenReturn(PaymentMethod.UPI);
        when(existing.getReference()).thenReturn("ref-1");
        when(existing.getRemarks()).thenReturn("advance");
        when(existing.getId()).thenReturn(UUID.randomUUID());
        when(existing.getReceiptNumber()).thenReturn("RCPT-0000000001");
        when(existing.getStatus()).thenReturn(PaymentStatus.SUCCESS);
        when(existing.getRefundedAmount()).thenReturn(BigDecimal.ZERO);

        PaymentResponse response = service.receive(
                libraryId, candidateId, subscriptionId, "key-1",
                new PaymentRequest(new BigDecimal("25.00"), PaymentMethod.UPI, "ref-1", "advance")
        );

        assertEquals("RCPT-0000000001", response.receiptNumber());
        verify(paymentRepository, never()).saveAndFlush(any(Payment.class));
        verifyNoInteractions(subscription);
    }

    @Test
    void rejectsNonPositivePaymentAmounts() {
        assertThrows(ApiException.class, () -> service.receive(
                libraryId, candidateId, subscriptionId, "key-1",
                new PaymentRequest(BigDecimal.ZERO, PaymentMethod.CASH, null, null)
        ));
        verify(paymentRepository, never()).saveAndFlush(any(Payment.class));
    }

    @Test
    void candidateHistoryDoesNotRequireStaffAccessOrExposeInternalRemarks() {
        when(accessService.currentUserId()).thenReturn(userId);
        when(candidateRepository.findByUserId(userId)).thenReturn(Optional.of(candidate));
        when(candidate.getId()).thenReturn(candidateId);
        when(candidate.getLibraryId()).thenReturn(libraryId);
        when(candidateRepository.findByIdAndLibraryId(candidateId, libraryId)).thenReturn(Optional.of(candidate));
        Payment payment = Payment.receive(
                "RCPT-0000000001", "key", libraryId, candidateId, subscriptionId,
                new BigDecimal("25.00"), PaymentMethod.CASH, null, "internal note",
                userId, Instant.now()
        );
        when(paymentRepository.search(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(payment)));

        PaymentResponse response = service.authenticatedCandidateHistory(0, 20).getContent().getFirst();

        assertEquals("RCPT-0000000001", response.receiptNumber());
        assertNull(response.remarks());
        assertNull(response.receivedBy());
        verify(accessService, never()).canAccess(any());
    }

    @Test
    void rejectsCrossLibraryPaymentCreation() {
        when(accessService.canAccess(libraryId)).thenReturn(false);
        assertThrows(ApiException.class, () -> service.receive(
                libraryId, candidateId, subscriptionId, "key-1",
                new PaymentRequest(BigDecimal.ONE, PaymentMethod.CASH, null, null)
        ));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    void rejectsRefundsThatExceedTheSuccessfulPaymentAmount() {
        UUID paymentId = UUID.randomUUID();
        Payment payment = mock(Payment.class);
        when(paymentRepository.lockById(paymentId)).thenReturn(Optional.of(payment));
        when(payment.getLibraryId()).thenReturn(libraryId);
        when(payment.getCandidateId()).thenReturn(candidateId);
        when(payment.getSubscriptionId()).thenReturn(subscriptionId);
        when(payment.getAmount()).thenReturn(new BigDecimal("20.00"));
        when(refundRepository.totalRefunded(paymentId)).thenReturn(new BigDecimal("19.00"));
        when(subscriptionRepository.lockByIdAndCandidateIdAndLibraryId(subscriptionId, candidateId, libraryId))
                .thenReturn(Optional.of(subscription));

        assertThrows(ApiException.class, () -> service.refund(
                libraryId, paymentId, new RefundRequest(new BigDecimal("2.00"), "duplicate", null)
        ));

        verify(refundRepository, never()).saveAndFlush(any(PaymentRefund.class));
        verify(payment, never()).addRefund(any(BigDecimal.class));
        verify(subscription, never()).recordRefund(any(BigDecimal.class));
    }

    @Test
    void recordsPartialRefundAsASeparateRefundRow() {
        UUID paymentId = UUID.randomUUID();
        Payment payment = mock(Payment.class);
        when(paymentRepository.lockById(paymentId)).thenReturn(Optional.of(payment));
        when(payment.getLibraryId()).thenReturn(libraryId);
        when(payment.getCandidateId()).thenReturn(candidateId);
        when(payment.getSubscriptionId()).thenReturn(subscriptionId);
        when(payment.getAmount()).thenReturn(new BigDecimal("20.00"));
        when(refundRepository.totalRefunded(paymentId)).thenReturn(BigDecimal.ZERO);
        when(subscriptionRepository.lockByIdAndCandidateIdAndLibraryId(subscriptionId, candidateId, libraryId))
                .thenReturn(Optional.of(subscription));
        when(refundRepository.saveAndFlush(any(PaymentRefund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(user.getFullName()).thenReturn("Staff Member");

        PaymentRefundResponse response = service.refund(
                libraryId, paymentId, new RefundRequest(new BigDecimal("5.00"), "overpayment", "rf-1")
        );

        assertEquals(new BigDecimal("5.00"), response.amount());
        assertEquals("overpayment", response.reason());
        verify(refundRepository).saveAndFlush(any(PaymentRefund.class));
        verify(payment).addRefund(new BigDecimal("5.00"));
        verify(subscription).recordRefund(new BigDecimal("5.00"));
    }

    @Test
    void fullRefundIsRecordedWithoutDeletingThePayment() {
        UUID paymentId = UUID.randomUUID();
        Payment payment = mock(Payment.class);
        when(paymentRepository.lockById(paymentId)).thenReturn(Optional.of(payment));
        when(payment.getLibraryId()).thenReturn(libraryId);
        when(payment.getCandidateId()).thenReturn(candidateId);
        when(payment.getSubscriptionId()).thenReturn(subscriptionId);
        when(payment.getAmount()).thenReturn(new BigDecimal("20.00"));
        when(refundRepository.totalRefunded(paymentId)).thenReturn(BigDecimal.ZERO);
        when(subscriptionRepository.lockByIdAndCandidateIdAndLibraryId(subscriptionId, candidateId, libraryId))
                .thenReturn(Optional.of(subscription));
        when(refundRepository.saveAndFlush(any(PaymentRefund.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(user.getFullName()).thenReturn("Staff Member");

        PaymentRefundResponse response = service.refund(
                libraryId, paymentId, new RefundRequest(new BigDecimal("20.00"), "full refund", "rf-full")
        );

        assertEquals(new BigDecimal("20.00"), response.amount());
        verify(paymentRepository, never()).delete(any());
        verify(refundRepository).saveAndFlush(any(PaymentRefund.class));
    }
}
