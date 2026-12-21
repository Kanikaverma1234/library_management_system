package com.librarymanagement.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        String receiptNumber,
        UUID libraryId,
        UUID candidateId,
        UUID subscriptionId,
        BigDecimal amount,
        BigDecimal refundedAmount,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        String reference,
        String remarks,
        UUID receivedBy,
        Instant receivedAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getReceiptNumber(),
                payment.getLibraryId(),
                payment.getCandidateId(),
                payment.getSubscriptionId(),
                payment.getAmount(),
                payment.getRefundedAmount(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                payment.getReference(),
                payment.getRemarks(),
                payment.getReceivedBy(),
                payment.getReceivedAt()
        );
    }

    public PaymentResponse candidateView() {
        return new PaymentResponse(
                id, receiptNumber, libraryId, candidateId, subscriptionId, amount, refundedAmount,
                paymentMethod, status, reference, null, null, receivedAt
        );
    }
}
