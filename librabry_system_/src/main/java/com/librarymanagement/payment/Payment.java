package com.librarymanagement.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "receipt_number", nullable = false, unique = true, length = 40)
    private String receiptNumber;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus status;

    @Column(length = 255)
    private String reference;

    @Column(columnDefinition = "text")
    private String remarks;

    @Column(name = "received_by", nullable = false)
    private UUID receivedBy;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "refunded_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundedAmount = BigDecimal.ZERO;

    protected Payment() {
    }

    public static Payment receive(
            String receiptNumber,
            String idempotencyKey,
            UUID libraryId,
            UUID candidateId,
            UUID subscriptionId,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            String reference,
            String remarks,
            UUID receivedBy,
            Instant receivedAt
    ) {
        Payment payment = new Payment();
        payment.id = UUID.randomUUID();
        payment.receiptNumber = receiptNumber;
        payment.idempotencyKey = idempotencyKey;
        payment.libraryId = libraryId;
        payment.candidateId = candidateId;
        payment.subscriptionId = subscriptionId;
        payment.amount = amount;
        payment.paymentMethod = paymentMethod;
        payment.status = PaymentStatus.SUCCESS;
        payment.reference = reference;
        payment.remarks = remarks;
        payment.receivedBy = receivedBy;
        payment.receivedAt = receivedAt;
        payment.refundedAmount = BigDecimal.ZERO;
        return payment;
    }

    public void addRefund(BigDecimal amount) {
        refundedAmount = refundedAmount.add(amount);
        status = refundedAmount.compareTo(this.amount) == 0
                ? PaymentStatus.REFUNDED
                : PaymentStatus.PARTIALLY_REFUNDED;
    }

    public UUID getId() { return id; }
    public String getReceiptNumber() { return receiptNumber; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getCandidateId() { return candidateId; }
    public UUID getSubscriptionId() { return subscriptionId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentStatus getStatus() { return status; }
    public String getReference() { return reference; }
    public String getRemarks() { return remarks; }
    public UUID getReceivedBy() { return receivedBy; }
    public Instant getReceivedAt() { return receivedAt; }
    public BigDecimal getRefundedAmount() { return refundedAmount; }
}
