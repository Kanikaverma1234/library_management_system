package com.librarymanagement.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_refunds")
public class PaymentRefund {

    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(length = 255)
    private String reference;

    @Column(name = "processed_by", nullable = false)
    private UUID processedBy;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected PaymentRefund() {
    }

    public static PaymentRefund create(
            UUID paymentId,
            BigDecimal amount,
            String reason,
            String reference,
            UUID processedBy,
            Instant processedAt
    ) {
        PaymentRefund refund = new PaymentRefund();
        refund.id = UUID.randomUUID();
        refund.paymentId = paymentId;
        refund.amount = amount;
        refund.reason = reason;
        refund.reference = reference;
        refund.processedBy = processedBy;
        refund.processedAt = processedAt;
        return refund;
    }

    public UUID getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public BigDecimal getAmount() { return amount; }
    public String getReason() { return reason; }
    public String getReference() { return reference; }
    public UUID getProcessedBy() { return processedBy; }
    public Instant getProcessedAt() { return processedAt; }
}
