package com.ozanalpkaya.fulfillflow.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One inventory item's share of a reservation: how many units of a given
 * variant are held in a given warehouse.
 */
@Entity
@Table(name = "inventory_reservation_items")
public class InventoryReservationItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private InventoryReservation reservation;

    @Column(name = "inventory_item_id", nullable = false)
    private UUID inventoryItemId;

    @Column(name = "product_variant_id", nullable = false)
    private UUID productVariantId;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected InventoryReservationItem() {
    }

    public InventoryReservationItem(
            UUID id,
            InventoryReservation reservation,
            UUID inventoryItemId,
            UUID productVariantId,
            UUID warehouseId,
            int quantity,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.reservation = reservation;
        this.inventoryItemId = inventoryItemId;
        this.productVariantId = productVariantId;
        this.warehouseId = warehouseId;
        this.quantity = quantity;
        this.createdAt = createdAt;
    }

    static InventoryReservationItem create(
            InventoryReservation reservation,
            InventoryItem inventoryItem,
            int quantity
    ) {
        return new InventoryReservationItem(
                UUID.randomUUID(),
                reservation,
                inventoryItem.getId(),
                inventoryItem.getProductVariantId(),
                inventoryItem.getWarehouseId(),
                quantity,
                OffsetDateTime.now()
        );
    }

    public UUID getId() {
        return id;
    }

    public InventoryReservation getReservation() {
        return reservation;
    }

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public UUID getProductVariantId() {
        return productVariantId;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public int getQuantity() {
        return quantity;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
