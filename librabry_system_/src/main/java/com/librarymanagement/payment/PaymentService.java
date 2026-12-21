package com.librarymanagement.payment;

import com.librarymanagement.audit.AuditService;
import com.librarymanagement.candidate.Candidate;
import com.librarymanagement.candidate.CandidateRepository;
import com.librarymanagement.common.exception.ApiException;
import com.librarymanagement.common.exception.ErrorCode;
import com.librarymanagement.library.Library;
import com.librarymanagement.library.LibraryRepository;
import com.librarymanagement.library.LibraryStatus;
import com.librarymanagement.notification.NotificationService;
import com.librarymanagement.notification.NotificationType;
import com.librarymanagement.security.LibraryAccessService;
import com.librarymanagement.subscription.CandidateSubscription;
import com.librarymanagement.subscription.CandidateSubscriptionRepository;
import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.User;
import com.librarymanagement.users.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentRefundRepository refundRepository;
    private final CandidateRepository candidateRepository;
    private final CandidateSubscriptionRepository subscriptionRepository;
    private final LibraryRepository libraryRepository;
    private final UserRepository userRepository;
    private final LibraryAccessService accessService;
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentRefundRepository refundRepository,
            CandidateRepository candidateRepository,
            CandidateSubscriptionRepository subscriptionRepository,
            LibraryRepository libraryRepository,
            UserRepository userRepository,
            LibraryAccessService accessService,
            JdbcTemplate jdbcTemplate,
            AuditService auditService,
            NotificationService notificationService
    ) {
        this.paymentRepository = paymentRepository;
        this.refundRepository = refundRepository;
        this.candidateRepository = candidateRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.libraryRepository = libraryRepository;
        this.userRepository = userRepository;
        this.accessService = accessService;
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional
    public PaymentResponse receive(
            UUID libraryId,
            UUID candidateId,
            UUID subscriptionId,
            String idempotencyKey,
            PaymentRequest request
    ) {
        User receiver = requireStaffLibrary(libraryId);
        Library library = requireLibrary(libraryId);
        if (library.getStatus() != LibraryStatus.ACTIVE) {
            throw new ApiException("Payments cannot be recorded for an inactive library.", ErrorCode.CONFLICT);
        }
        Candidate candidate = candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found in this library.", ErrorCode.NOT_FOUND));
        validateAmount(request.amount());
        String key = normalizeIdempotencyKey(idempotencyKey);

        Payment prior = paymentRepository.findByIdempotencyKey(key).orElse(null);
        if (prior != null) {
            return replayOrReject(prior, libraryId, candidateId, subscriptionId, request);
        }

        CandidateSubscription subscription = subscriptionRepository
                .lockByIdAndCandidateIdAndLibraryId(subscriptionId, candidateId, libraryId)
                .orElseThrow(() -> new ApiException(
                        "Subscription not found for this candidate and library.", ErrorCode.NOT_FOUND
                ));

        prior = paymentRepository.findByIdempotencyKey(key).orElse(null);
        if (prior != null) {
            return replayOrReject(prior, libraryId, candidateId, subscriptionId, request);
        }

        if (request.amount().compareTo(subscription.getRemainingBalance()) > 0) {
            throw new ApiException("Payment exceeds the subscription's remaining balance.", ErrorCode.VALIDATION_ERROR);
        }

        Long receiptSequence = jdbcTemplate.queryForObject("SELECT nextval('payment_receipt_seq')", Long.class);
        if (receiptSequence == null) {
            throw new ApiException("Could not allocate a receipt number.", ErrorCode.INTERNAL_SERVER_ERROR);
        }
        String receiptNumber = "RCPT-" + String.format("%010d", receiptSequence);
        Payment payment = Payment.receive(
                receiptNumber,
                key,
                libraryId,
                candidate.getId(),
                subscription.getId(),
                request.amount(),
                request.paymentMethod(),
                normalizeOptional(request.reference()),
                normalizeOptional(request.remarks()),
                receiver.getId(),
                Instant.now()
        );
        paymentRepository.saveAndFlush(payment);
        subscription.recordPayment(request.amount());
        auditService.record("PAYMENT", payment.getId(), libraryId, "PAYMENT_CREATED",
                "Payment recorded using " + request.paymentMethod().name() + ".");
        notificationService.notifyCandidate(candidateId, NotificationType.PAYMENT_RECEIVED,
                "Payment received", "Your payment has been recorded. Receipt: " + receiptNumber + ".", null);
        return PaymentResponse.from(payment);
    }

    @Transactional
    public PaymentRefundResponse refund(UUID libraryId, UUID paymentId, RefundRequest request) {
        User processor = requireStaffLibrary(libraryId);
        validateAmount(request.amount());
        Payment payment = paymentRepository.lockById(paymentId)
                .orElseThrow(() -> new ApiException("Payment not found.", ErrorCode.NOT_FOUND));
        if (!payment.getLibraryId().equals(libraryId)) {
            throw new ApiException("Payment not found in this library.", ErrorCode.NOT_FOUND);
        }
        CandidateSubscription subscription = subscriptionRepository
                .lockByIdAndCandidateIdAndLibraryId(
                        payment.getSubscriptionId(), payment.getCandidateId(), payment.getLibraryId()
                )
                .orElseThrow(() -> new ApiException("Payment subscription not found.", ErrorCode.NOT_FOUND));
        BigDecimal refunded = refundRepository.totalRefunded(paymentId);
        if (refunded.add(request.amount()).compareTo(payment.getAmount()) > 0) {
            throw new ApiException("Cumulative refunds cannot exceed the successful payment amount.",
                    ErrorCode.VALIDATION_ERROR);
        }

        Instant processedAt = Instant.now();
        PaymentRefund refund = PaymentRefund.create(
                paymentId,
                request.amount(),
                request.reason().trim(),
                normalizeOptional(request.reference()),
                processor.getId(),
                processedAt
        );
        refundRepository.saveAndFlush(refund);
        payment.addRefund(request.amount());
        subscription.recordRefund(request.amount());
        auditService.record("PAYMENT_REFUND", refund.getId(), libraryId, "REFUND_CREATED",
                "Refund processed for payment " + payment.getReceiptNumber() + ".");
        notificationService.notifyCandidate(payment.getCandidateId(), NotificationType.PAYMENT_REFUNDED,
                "Payment refund recorded", "A refund has been recorded for receipt "
                        + payment.getReceiptNumber() + ".", null);
        return toRefundResponse(refund, processor);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> search(
            UUID libraryId,
            UUID candidateId,
            UUID subscriptionId,
            PaymentMethod method,
            PaymentStatus status,
            String receiptNumber,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size
    ) {
        requireStaffLibrary(libraryId);
        validatePage(page, size);
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new ApiException("End date must be on or after start date.", ErrorCode.VALIDATION_ERROR);
        }
        if (candidateId != null) {
            requireCandidate(libraryId, candidateId);
        }
        if (subscriptionId != null) {
            requireSubscription(libraryId, subscriptionId);
        }
        return queryPayments(
                libraryId, candidateId, subscriptionId, method, status,
                receiptNumber, fromDate, toDate, page, size
        ).map(PaymentResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> candidateHistory(UUID libraryId, UUID candidateId, int page, int size) {
        requireCandidate(libraryId, candidateId);
        validatePage(page, size);
        return queryPayments(libraryId, candidateId, null, null, null, null, null, null, page, size)
                .map(PaymentResponse::from)
                .map(PaymentResponse::candidateView);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> subscriptionHistory(UUID libraryId, UUID subscriptionId, int page, int size) {
        CandidateSubscription subscription = requireSubscription(libraryId, subscriptionId);
        return search(libraryId, subscription.getCandidateId(), subscriptionId,
                null, null, null, null, null, page, size);
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> authenticatedCandidateHistory(int page, int size) {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        return candidateHistory(candidate.getLibraryId(), candidate.getId(), page, size);
    }

    @Transactional(readOnly = true)
    public PaymentReceiptResponse receipt(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException("Payment not found.", ErrorCode.NOT_FOUND));
        if (!accessService.canAccess(payment.getLibraryId())) {
            throw new ApiException("Payment not found.", ErrorCode.NOT_FOUND);
        }
        requireCurrentUserLibrary(payment.getLibraryId());
        return loadReceipt(payment, true);
    }

    @Transactional(readOnly = true)
    public PaymentReceiptResponse receiptForAuthenticatedCandidate(UUID paymentId) {
        UUID userId = accessService.currentUserId();
        Candidate candidate = candidateRepository.findByUserId(userId)
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        Payment payment = paymentRepository.findById(paymentId)
                .filter(p -> p.getCandidateId().equals(candidate.getId())
                        && p.getLibraryId().equals(candidate.getLibraryId()))
                .orElseThrow(() -> new ApiException("Payment not found.", ErrorCode.NOT_FOUND));
        return loadReceipt(payment, false);
    }

    @Transactional(readOnly = true)
    public List<PaymentRefundResponse> refunds(UUID libraryId, UUID paymentId) {
        requireStaffLibrary(libraryId);
        Payment payment = paymentRepository.findByIdAndLibraryId(paymentId, libraryId)
                .orElseThrow(() -> new ApiException("Payment not found.", ErrorCode.NOT_FOUND));
        return refundRepository.findByPaymentIdOrderByProcessedAtDesc(payment.getId()).stream()
                .map(this::toRefundResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionFinancialResponse financialSummary(UUID libraryId, UUID subscriptionId) {
        requireStaffLibrary(libraryId);
        return toFinancialResponse(requireSubscription(libraryId, subscriptionId));
    }

    @Transactional(readOnly = true)
    public SubscriptionFinancialResponse financialSummaryForAuthenticatedCandidate() {
        Candidate candidate = candidateRepository.findByUserId(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Candidate profile not found.", ErrorCode.NOT_FOUND));
        CandidateSubscription subscription = subscriptionRepository.findCurrent(candidate.getId())
                .filter(s -> s.getLibraryId().equals(candidate.getLibraryId()))
                .orElseThrow(() -> new ApiException("Current subscription not found.", ErrorCode.NOT_FOUND));
        return toFinancialResponse(subscription);
    }

    private PaymentResponse replayOrReject(
            Payment prior,
            UUID libraryId,
            UUID candidateId,
            UUID subscriptionId,
            PaymentRequest request
    ) {
        if (!prior.getLibraryId().equals(libraryId)
                || !prior.getCandidateId().equals(candidateId)
                || !prior.getSubscriptionId().equals(subscriptionId)
                || prior.getAmount().compareTo(request.amount()) != 0
                || prior.getPaymentMethod() != request.paymentMethod()
                || !same(prior.getReference(), normalizeOptional(request.reference()))
                || !same(prior.getRemarks(), normalizeOptional(request.remarks()))) {
            throw new ApiException("Idempotency key was already used for a different payment.",
                    ErrorCode.CONFLICT);
        }
        return PaymentResponse.from(prior);
    }

    private Page<Payment> queryPayments(
            UUID libraryId,
            UUID candidateId,
            UUID subscriptionId,
            PaymentMethod method,
            PaymentStatus status,
            String receiptNumber,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size
    ) {
        ZoneId timezone = ZoneId.of(requireLibrary(libraryId).getTimezone());
        Instant from = fromDate == null ? null : fromDate.atStartOfDay(timezone).toInstant();
        Instant to = toDate == null ? null : toDate.plusDays(1).atStartOfDay(timezone).toInstant();
        return paymentRepository.search(
                libraryId, candidateId, subscriptionId, method, status, normalizeOptional(receiptNumber),
                from, to, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt"))
        );
    }

    @Transactional(readOnly = true)
    public String receiptHtml(UUID paymentId) {
        return PaymentReceiptRenderer.render(receipt(paymentId));
    }

    @Transactional(readOnly = true)
    public String receiptHtmlForAuthenticatedCandidate(UUID paymentId) {
        return PaymentReceiptRenderer.render(receiptForAuthenticatedCandidate(paymentId));
    }

    private PaymentReceiptResponse loadReceipt(Payment payment, boolean includeInternalRemarks) {
        Library library = requireLibrary(payment.getLibraryId());
        Candidate candidate = candidateRepository.findByIdAndLibraryId(payment.getCandidateId(), payment.getLibraryId())
                .orElseThrow(() -> new ApiException("Receipt candidate not found.", ErrorCode.NOT_FOUND));
        CandidateSubscription subscription = subscriptionRepository.findById(payment.getSubscriptionId())
                .orElseThrow(() -> new ApiException("Receipt subscription not found.", ErrorCode.NOT_FOUND));
        User receiver = userRepository.findById(payment.getReceivedBy())
                .orElseThrow(() -> new ApiException("Receipt receiver not found.", ErrorCode.NOT_FOUND));
        List<PaymentRefundResponse> refunds = refundRepository.findByPaymentIdOrderByProcessedAtDesc(payment.getId())
                .stream().map(this::toRefundResponse).toList();
        return new PaymentReceiptResponse(
                payment.getReceiptNumber(),
                library.getName(),
                library.getLibraryCode(),
                library.getAddress(),
                library.getContactNumber(),
                candidate.getFullName(),
                candidate.getCandidateCode(),
                subscription.getId(),
                subscription.getStartsAt(),
                subscription.getExpiresAt(),
                subscription.getPriceSnapshot(),
                payment.getAmount(),
                payment.getRefundedAmount(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                payment.getReference(),
                includeInternalRemarks ? payment.getRemarks() : null,
                receiver.getFullName(),
                payment.getReceivedAt(),
                refunds
        );
    }

    private PaymentRefundResponse toRefundResponse(PaymentRefund refund) {
        User processor = userRepository.findById(refund.getProcessedBy())
                .orElseThrow(() -> new ApiException("Refund processor not found.", ErrorCode.NOT_FOUND));
        return toRefundResponse(refund, processor);
    }

    private PaymentRefundResponse toRefundResponse(PaymentRefund refund, User processor) {
        return new PaymentRefundResponse(
                refund.getId(),
                refund.getPaymentId(),
                refund.getAmount(),
                refund.getReason(),
                refund.getReference(),
                processor.getId(),
                processor.getFullName(),
                refund.getProcessedAt()
        );
    }

    private SubscriptionFinancialResponse toFinancialResponse(CandidateSubscription subscription) {
        return new SubscriptionFinancialResponse(
                subscription.getId(),
                subscription.getPriceSnapshot(),
                subscription.getAmountPaid(),
                subscription.getAmountRefunded(),
                subscription.getRemainingBalance(),
                subscription.getPaymentStatus()
        );
    }

    private Candidate requireCandidate(UUID libraryId, UUID candidateId) {
        return candidateRepository.findByIdAndLibraryId(candidateId, libraryId)
                .orElseThrow(() -> new ApiException("Candidate not found in this library.", ErrorCode.NOT_FOUND));
    }

    private CandidateSubscription requireSubscription(UUID libraryId, UUID subscriptionId) {
        CandidateSubscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new ApiException("Subscription not found.", ErrorCode.NOT_FOUND));
        if (!subscription.getLibraryId().equals(libraryId)) {
            throw new ApiException("Subscription not found in this library.", ErrorCode.NOT_FOUND);
        }
        return subscription;
    }

    private User requireStaffLibrary(UUID libraryId) {
        if (!accessService.canAccess(libraryId)) {
            throw new ApiException("Library access denied.", ErrorCode.FORBIDDEN);
        }
        User user = currentUser();
        if (!accessService.isSuperAdmin() && !libraryId.equals(user.getLibraryId())) {
            throw new ApiException("Library access denied.", ErrorCode.FORBIDDEN);
        }
        requireLibrary(libraryId);
        return user;
    }

    private void requireCurrentUserLibrary(UUID libraryId) {
        User user = currentUser();
        if (!accessService.isSuperAdmin() && !libraryId.equals(user.getLibraryId())) {
            throw new ApiException("Library access denied.", ErrorCode.FORBIDDEN);
        }
    }

    private User currentUser() {
        User user = userRepository.findById(accessService.currentUserId())
                .orElseThrow(() -> new ApiException("Authenticated user not found.", ErrorCode.UNAUTHORIZED));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ApiException("Authenticated user is inactive.", ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    private Library requireLibrary(UUID libraryId) {
        return libraryRepository.findById(libraryId)
                .orElseThrow(() -> new ApiException("Library not found.", ErrorCode.NOT_FOUND));
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0
                || amount.stripTrailingZeros().scale() > 2
                || amount.precision() > 12) {
            throw new ApiException("Amount must be positive and have at most two decimal places.",
                    ErrorCode.VALIDATION_ERROR);
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException("Page must be non-negative and size must be between 1 and 100.",
                    ErrorCode.VALIDATION_ERROR);
        }
    }

    private String normalizeIdempotencyKey(String key) {
        if (key == null || key.isBlank() || key.trim().length() > 100) {
            throw new ApiException("A valid idempotency key of at most 100 characters is required.",
                    ErrorCode.VALIDATION_ERROR);
        }
        return key.trim();
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private boolean same(String first, String second) {
        return first == null ? second == null : first.equals(second);
    }
}
