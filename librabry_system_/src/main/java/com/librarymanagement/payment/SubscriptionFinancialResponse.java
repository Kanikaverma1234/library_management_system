package com.librarymanagement.payment;

import java.math.BigDecimal;
import java.util.UUID;

public record SubscriptionFinancialResponse(
        UUID subscriptionId,
        BigDecimal subscriptionPrice,
        BigDecimal amountPaid,
        BigDecimal amountRefunded,
        BigDecimal remainingBalance,
        String paymentStatus
) {
}
