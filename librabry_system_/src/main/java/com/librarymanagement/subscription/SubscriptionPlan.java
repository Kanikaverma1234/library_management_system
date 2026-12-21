package com.librarymanagement.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlan {

    @Id
    private UUID id;

    @Column(name = "library_id")
    private UUID libraryId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "duration_days", nullable = false)
    private int durationDays;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SubscriptionPlan() {
    }

    public static SubscriptionPlan create(
            UUID libraryId, String name, int durationDays, BigDecimal price, String description
    ) {
        SubscriptionPlan plan = new SubscriptionPlan();
        plan.id = UUID.randomUUID();
        plan.libraryId = libraryId;
        plan.name = name;
        plan.durationDays = durationDays;
        plan.price = price;
        plan.description = description;
        plan.active = true;
        return plan;
    }

    public void update(String name, int durationDays, BigDecimal price, String description, boolean active) {
        this.name = name;
        this.durationDays = durationDays;
        this.price = price;
        this.description = description;
        this.active = active;
    }

    @PrePersist
    void setCreationTimestamps() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void setUpdateTimestamp() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getLibraryId() { return libraryId; }
    public String getName() { return name; }
    public int getDurationDays() { return durationDays; }
    public BigDecimal getPrice() { return price; }
    public String getDescription() { return description; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
