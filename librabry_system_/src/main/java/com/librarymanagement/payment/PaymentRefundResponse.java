package com.librarymanagement.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentRefundResponse(
        UUID id,
        UUID paymentId,
        BigDecimal amount,
        String reason,
        String reference,
        UUID processedBy,
        String processedByName,
        Instant processedAt
) {
}
