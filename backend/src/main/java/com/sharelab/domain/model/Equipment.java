package com.sharelab.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "equipment")
public class Equipment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(name = "model", length = 100)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition", nullable = false, length = 20)
    private EquipmentCondition condition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EquipmentStatus status = EquipmentStatus.ACTIVE;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Equipment() {
        // Required by JPA
    }

    public Equipment(
            String name,
            String description,
            String model,
            EquipmentCondition condition,
            Category category,
            Organization organization
    ) {
        this.name = requireNonBlank(name, "Equipment name must not be blank");
        this.description = requireNonBlank(description, "Equipment description must not be blank");
        this.model = normalizeOptional(model);
        this.condition = Objects.requireNonNull(condition, "Equipment condition must not be null");
        this.category = Objects.requireNonNull(category, "Category must not be null");
        this.organization = Objects.requireNonNull(organization, "Organization must not be null");
        this.status = EquipmentStatus.ACTIVE;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = EquipmentStatus.ACTIVE;
        }
    }

    public void updateDetails(
            String name,
            String description,
            String model,
            EquipmentCondition condition,
            Category category
    ) {
        this.name = requireNonBlank(name, "Equipment name must not be blank");
        this.description = requireNonBlank(description, "Equipment description must not be blank");
        this.model = normalizeOptional(model);
        this.condition = Objects.requireNonNull(condition, "Equipment condition must not be null");
        this.category = Objects.requireNonNull(category, "Category must not be null");
    }

    public void deactivate() {
        this.status = EquipmentStatus.INACTIVE;
    }

    public void reactivate() {
        this.status = EquipmentStatus.ACTIVE;
    }

    public boolean isActive() {
        return this.status == EquipmentStatus.ACTIVE;
    }

    public boolean isOwnedBy(Long organizationId) {
        return organizationId != null
                && this.organization != null
                && organizationId.equals(this.organization.getId());
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getModel() {
        return model;
    }

    public EquipmentCondition getCondition() {
        return condition;
    }

    public Category getCategory() {
        return category;
    }

    public Organization getOrganization() {
        return organization;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
