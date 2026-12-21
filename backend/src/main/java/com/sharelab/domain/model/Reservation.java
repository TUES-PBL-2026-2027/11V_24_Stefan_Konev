package com.sharelab.domain.model;

import com.sharelab.domain.exception.BusinessRuleException;
import com.sharelab.domain.exception.ConflictException;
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
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "reservations")
public class Reservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_user_id", nullable = false)
    private User requestedBy;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_user_id")
    private User decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "request_note", columnDefinition = "TEXT")
    private String requestNote;

    protected Reservation() {
        // Required by JPA
    }

    public Reservation(
            Equipment equipment,
            User requestedBy,
            LocalDate startDate,
            LocalDate endDate,
            String requestNote
    ) {
        this.equipment = Objects.requireNonNull(equipment, "Equipment must not be null");
        this.requestedBy = Objects.requireNonNull(requestedBy, "Requesting user must not be null");
        this.startDate = Objects.requireNonNull(startDate, "Start date must not be null");
        this.endDate = Objects.requireNonNull(endDate, "End date must not be null");
        if (endDate.isBefore(startDate)) {
            throw new BusinessRuleException("End date cannot be before start date.");
        }
        this.status = ReservationStatus.PENDING;
        this.decidedBy = null;
        this.decidedAt = null;
        this.requestNote = normalizeOptional(requestNote);
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.status == null) {
            this.status = ReservationStatus.PENDING;
        }
    }

    public void approve(User admin, Instant decidedAt) {
        ensurePending("approve");
        this.decidedBy = Objects.requireNonNull(admin, "Deciding admin must not be null");
        this.decidedAt = Objects.requireNonNull(decidedAt, "Decision timestamp must not be null");
        this.status = ReservationStatus.APPROVED;
    }

    public void reject(User admin, Instant decidedAt) {
        ensurePending("reject");
        this.decidedBy = Objects.requireNonNull(admin, "Deciding admin must not be null");
        this.decidedAt = Objects.requireNonNull(decidedAt, "Decision timestamp must not be null");
        this.status = ReservationStatus.REJECTED;
    }

    /**
     * Checks inclusive date-range overlap:
     * otherStart <= this.endDate AND otherEnd >= this.startDate.
     */
    public boolean overlaps(LocalDate otherStart, LocalDate otherEnd) {
        Objects.requireNonNull(otherStart, "Other start date must not be null");
        Objects.requireNonNull(otherEnd, "Other end date must not be null");
        return !otherStart.isAfter(this.endDate) && !otherEnd.isBefore(this.startDate);
    }

    public boolean isPending() {
        return this.status == ReservationStatus.PENDING;
    }

    public boolean isApproved() {
        return this.status == ReservationStatus.APPROVED;
    }

    public boolean isRejected() {
        return this.status == ReservationStatus.REJECTED;
    }

    public Long getId() {
        return id;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public User getRequestedBy() {
        return requestedBy;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public User getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getRequestNote() {
        return requestNote;
    }

    private void ensurePending(String action) {
        if (this.status != ReservationStatus.PENDING) {
            throw new ConflictException(
                    "Cannot " + action + " reservation with status " + this.status + "; only PENDING reservations can be decided."
            );
        }
    }

    private static String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
