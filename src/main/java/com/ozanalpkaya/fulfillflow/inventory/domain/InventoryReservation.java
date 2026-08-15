package com.ozanalpkaya.fulfillflow.inventory.domain;

import com.ozanalpkaya.fulfillflow.inventory.exception.InvalidReservationTransitionException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * The stock an order is holding, as a single all-or-nothing unit.
 *
 * <p>Status lives on the reservation rather than on its lines, which is what
 * makes "no partial reservation" structural: there is no state in which some of
 * an order's lines are held and others are not.
 *
 * <p>The order is referenced by id rather than by a JPA association — the
 * inventory module must not import the order module's entities.
 */
@Entity
@Table(name = "inventory_reservations")
public class InventoryReservation {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "released_at")
    private OffsetDateTime releasedAt;

    @OneToMany(
            mappedBy = "reservation",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<InventoryReservationItem> items = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected InventoryReservation() {
    }

    public InventoryReservation(
            UUID id,
            UUID orderId,
            ReservationStatus status,
            OffsetDateTime expiresAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.orderId = orderId;
        this.status = status;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static InventoryReservation create(
            UUID orderId,
            OffsetDateTime expiresAt
    ) {
        OffsetDateTime now = OffsetDateTime.now();

        return new InventoryReservation(
                UUID.randomUUID(),
                orderId,
                ReservationStatus.ACTIVE,
                expiresAt,
                now,
                now
        );
    }

    public void addItem(InventoryItem inventoryItem, int quantity) {
        this.items.add(
                InventoryReservationItem.create(this, inventoryItem, quantity)
        );
    }

    /** The stock was consumed — it does not return to the available pool. */
    public void confirm() {
        transitionTo(ReservationStatus.CONFIRMED);
    }

    /** The stock goes back to the available pool. */
    public void release() {
        transitionTo(ReservationStatus.RELEASED);
        this.releasedAt = OffsetDateTime.now();
    }

    /** The hold lapsed; like a release, but not caused by anyone. */
    public void expire() {
        transitionTo(ReservationStatus.EXPIRED);
        this.releasedAt = OffsetDateTime.now();
    }

    public boolean hasExpiredBy(OffsetDateTime instant) {
        return this.status.holdsStock() && this.expiresAt.isBefore(instant);
    }

    private void transitionTo(ReservationStatus target) {
        if (!this.status.canTransitionTo(target)) {
            throw new InvalidReservationTransitionException(
                    this.id,
                    this.status,
                    target
            );
        }

        this.status = target;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public OffsetDateTime getReleasedAt() {
        return releasedAt;
    }

    public List<InventoryReservationItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public long getVersion() {
        return version;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
