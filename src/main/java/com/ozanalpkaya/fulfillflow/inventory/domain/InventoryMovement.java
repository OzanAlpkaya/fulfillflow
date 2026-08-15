package com.ozanalpkaya.fulfillflow.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Append-only audit record of a single stock change. One row is written for
 * every change to an {@link InventoryItem}; rows are never updated or deleted.
 */
@Entity
@Table(name = "inventory_movements")
public class InventoryMovement {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_item_id", nullable = false)
    private InventoryItem inventoryItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 30)
    private InventoryMovementType movementType;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "available_quantity_after", nullable = false)
    private int availableQuantityAfter;

    @Column(name = "reserved_quantity_after", nullable = false)
    private int reservedQuantityAfter;

    @Column(length = 100)
    private String reference;

    @Column(length = 255)
    private String note;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected InventoryMovement() {
    }

    public InventoryMovement(
            UUID id,
            InventoryItem inventoryItem,
            InventoryMovementType movementType,
            int quantity,
            int availableQuantityAfter,
            int reservedQuantityAfter,
            String reference,
            String note,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.inventoryItem = inventoryItem;
        this.movementType = movementType;
        this.quantity = quantity;
        this.availableQuantityAfter = availableQuantityAfter;
        this.reservedQuantityAfter = reservedQuantityAfter;
        this.reference = reference;
        this.note = note;
        this.createdAt = createdAt;
    }

    /**
     * Records a change that has already been applied to {@code inventoryItem} —
     * the resulting quantities are read straight off the item.
     *
     * @param quantity the size of the change, always positive
     */
    public static InventoryMovement record(
            InventoryItem inventoryItem,
            InventoryMovementType movementType,
            int quantity,
            String reference,
            String note
    ) {
        return new InventoryMovement(
                UUID.randomUUID(),
                inventoryItem,
                movementType,
                quantity,
                inventoryItem.getAvailableQuantity(),
                inventoryItem.getReservedQuantity(),
                reference,
                note,
                OffsetDateTime.now()
        );
    }

    public UUID getId() {
        return id;
    }

    public InventoryItem getInventoryItem() {
        return inventoryItem;
    }

    public InventoryMovementType getMovementType() {
        return movementType;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getAvailableQuantityAfter() {
        return availableQuantityAfter;
    }

    public int getReservedQuantityAfter() {
        return reservedQuantityAfter;
    }

    public String getReference() {
        return reference;
    }

    public String getNote() {
        return note;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
