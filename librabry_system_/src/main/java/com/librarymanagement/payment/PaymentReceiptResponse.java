package com.librarymanagement.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PaymentReceiptResponse(
        String receiptNumber,
        String libraryName,
        String libraryCode,
        String libraryAddress,
        String libraryContact,
        String candidateName,
        String candidateCode,
        UUID subscriptionId,
        Instant subscriptionStartsAt,
        Instant subscriptionExpiresAt,
        BigDecimal subscriptionPrice,
        BigDecimal amount,
        BigDecimal refundedAmount,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        String reference,
        String remarks,
        String receivedByName,
        Instant receivedAt,
        List<PaymentRefundResponse> refunds
) {
}
