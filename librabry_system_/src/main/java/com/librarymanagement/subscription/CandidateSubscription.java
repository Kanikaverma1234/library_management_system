package com.librarymanagement.subscription;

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
@Table(name = "candidate_subscriptions")
public class CandidateSubscription {

    @Id
    private UUID id;

    @Column(name = "candidate_id", nullable = false)
    private UUID candidateId;

    @Column(name = "library_id", nullable = false)
    private UUID libraryId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    @Column(name = "price_snapshot", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceSnapshot;

    @Column(name = "amount_paid", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "amount_refunded", nullable = false, precision = 12, scale = 2)
    private BigDecimal amountRefunded = BigDecimal.ZERO;

    @Column(name = "remaining_balance", nullable = false, precision = 12, scale = 2)
    private BigDecimal remainingBalance = BigDecimal.ZERO;

    @Column(name = "payment_status", nullable = false, length = 30)
    private String paymentStatus = "UNPAID";

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private Instant updatedAt;

    protected CandidateSubscription() {
    }

    public static CandidateSubscription activate(
            UUID candidateId, UUID libraryId, SubscriptionPlan plan, Instant startsAt
    ) {
        CandidateSubscription subscription = new CandidateSubscription();
        subscription.id = UUID.randomUUID();
        subscription.candidateId = candidateId;
        subscription.libraryId = libraryId;
        subscription.planId = plan.getId();
        subscription.durationDays = plan.getDurationDays();
        subscription.priceSnapshot = plan.getPrice();
        subscription.remainingBalance = plan.getPrice();
        subscription.startsAt = startsAt;
        subscription.expiresAt = startsAt.plusSeconds(plan.getDurationDays() * 24L * 60 * 60);
        subscription.status = SubscriptionStatus.ACTIVE;
        return subscription;
    }

    public Instant extend(SubscriptionPlan plan, Instant now) {
        Instant previousExpiry = expiresAt;
        Instant base = expiresAt.isAfter(now) ? expiresAt : now;
        expiresAt = base.plusSeconds(plan.getDurationDays() * 24L * 60 * 60);
        durationDays += plan.getDurationDays();
        planId = plan.getId();
        priceSnapshot = priceSnapshot.add(plan.getPrice());
        status = SubscriptionStatus.ACTIVE;
        updateFinancialStatus();
        return previousExpiry;
    }

    public Instant extend(int days, Instant now) {
        Instant previousExpiry = expiresAt;
        Instant base = expiresAt.isAfter(now) ? expiresAt : now;
        expiresAt = base.plusSeconds(days * 24L * 60 * 60);
        durationDays += days;
        status = SubscriptionStatus.ACTIVE;
        return previousExpiry;
    }

    public void setStatus(SubscriptionStatus status) {
        this.status = status;
    }

    public void recordPayment(BigDecimal amount) {
        amountPaid = amountPaid.add(amount);
        updateFinancialStatus();
    }

    public void recordRefund(BigDecimal amount) {
        amountRefunded = amountRefunded.add(amount);
        updateFinancialStatus();
    }

    private void updateFinancialStatus() {
        BigDecimal netPaid = amountPaid.subtract(amountRefunded);
        remainingBalance = priceSnapshot.subtract(netPaid).max(BigDecimal.ZERO);
        if (amountRefunded.signum() > 0) {
            paymentStatus = netPaid.signum() == 0 ? "REFUNDED" : "PARTIALLY_REFUNDED";
        } else if (netPaid.signum() == 0) {
            paymentStatus = "UNPAID";
        } else if (remainingBalance.signum() == 0) {
            paymentStatus = "PAID";
        } else {
            paymentStatus = "PARTIALLY_PAID";
        }
    }

    public UUID getId() { return id; }
    public UUID getCandidateId() { return candidateId; }
    public UUID getLibraryId() { return libraryId; }
    public UUID getPlanId() { return planId; }
    public int getDurationDays() { return durationDays; }
    public BigDecimal getPriceSnapshot() { return priceSnapshot; }
    public BigDecimal getAmountPaid() { return amountPaid; }
    public BigDecimal getAmountRefunded() { return amountRefunded; }
    public BigDecimal getRemainingBalance() { return remainingBalance; }
    public String getPaymentStatus() { return paymentStatus; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public SubscriptionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
