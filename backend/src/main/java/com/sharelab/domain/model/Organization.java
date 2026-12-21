package com.sharelab.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "organizations")
public class Organization {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 20)
    private OrganizationType type;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Column(name = "contact_email", nullable = false, length = 150)
    private String contactEmail;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected Organization() {
        // Required by JPA
    }

    public Organization(String name, OrganizationType type, String address, String contactEmail, String phone) {
        this.name = requireNonBlank(name, "Organization name must not be blank");
        this.type = Objects.requireNonNull(type, "Organization type must not be null");
        this.address = requireNonBlank(address, "Organization address must not be blank");
        this.contactEmail = requireNonBlank(contactEmail, "Contact email must not be blank");
        this.phone = normalizeOptional(phone);
        this.active = true;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public void updateProfile(String name, OrganizationType type, String address, String contactEmail, String phone) {
        this.name = requireNonBlank(name, "Organization name must not be blank");
        this.type = Objects.requireNonNull(type, "Organization type must not be null");
        this.address = requireNonBlank(address, "Organization address must not be blank");
        this.contactEmail = requireNonBlank(contactEmail, "Contact email must not be blank");
        this.phone = normalizeOptional(phone);
    }

    public void deactivate() {
        this.active = false;
    }

    public void reactivate() {
        this.active = true;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public OrganizationType getType() {
        return type;
    }

    public String getAddress() {
        return address;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isActive() {
        return active;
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
