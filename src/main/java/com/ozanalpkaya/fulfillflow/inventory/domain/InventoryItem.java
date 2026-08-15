package com.ozanalpkaya.fulfillflow.inventory.domain;

import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InvalidStockQuantityException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Stock held for a single product variant in a single warehouse.
 *
 * <p>The warehouse and the product variant are referenced by id rather than by a
 * JPA association — the inventory module must not import another module's
 * entities.
 */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    private UUID id;

    @Column(name = "warehouse_id", nullable = false)
    private UUID warehouseId;

    @Column(name = "product_variant_id", nullable = false)
    private UUID productVariantId;

    @Column(name = "available_quantity", nullable = false)
    private int availableQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected InventoryItem() {
    }

    public InventoryItem(
            UUID id,
            UUID warehouseId,
            UUID productVariantId,
            int availableQuantity,
            int reservedQuantity,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.warehouseId = warehouseId;
        this.productVariantId = productVariantId;
        this.availableQuantity = availableQuantity;
        this.reservedQuantity = reservedQuantity;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static InventoryItem create(
            UUID warehouseId,
            UUID productVariantId,
            int initialQuantity
    ) {
        if (initialQuantity < 0) {
            throw new InvalidStockQuantityException(
                    "Initial quantity cannot be negative: " + initialQuantity
            );
        }

        OffsetDateTime now = OffsetDateTime.now();

        return new InventoryItem(
                UUID.randomUUID(),
                warehouseId,
                productVariantId,
                initialQuantity,
                0,
                now,
                now
        );
    }

    /**
     * Adds stock to the available pool.
     */
    public void increaseStock(int quantity) {
        requirePositive(quantity);

        this.availableQuantity += quantity;
        this.updatedAt = OffsetDateTime.now();
    }

    /**
     * Removes stock from the available pool. Reserved stock is never consumed
     * here — a reservation is released back to available first (Sprint 4).
     */
    public void decreaseStock(int quantity) {
        requirePositive(quantity);

        if (quantity > this.availableQuantity) {
            throw new InsufficientStockException(
                    this.id,
                    this.availableQuantity,
                    quantity
            );
        }

        this.availableQuantity -= quantity;
        this.updatedAt = OffsetDateTime.now();
    }

    /**
     * Sets the available pool to an absolute value, e.g. after a stock count.
     *
     * @return the size of the correction, always positive
     */
    public int adjustTo(int newQuantity) {
        if (newQuantity < 0) {
            throw new InvalidStockQuantityException(
                    "Adjusted quantity cannot be negative: " + newQuantity
            );
        }

        if (newQuantity == this.availableQuantity) {
            throw new InvalidStockQuantityException(
                    "Adjustment does not change the available quantity: "
                            + newQuantity
            );
        }

        int delta = Math.abs(newQuantity - this.availableQuantity);

        this.availableQuantity = newQuantity;
        this.updatedAt = OffsetDateTime.now();

        return delta;
    }

    /**
     * Moves stock out of the available pool and into the reserved pool. The
     * total held in the warehouse is unchanged — the units are simply spoken
     * for.
     */
    public void reserve(int quantity) {
        requirePositive(quantity);

        if (quantity > this.availableQuantity) {
            throw new InsufficientStockException(
                    this.id,
                    this.availableQuantity,
                    quantity
            );
        }

        this.availableQuantity -= quantity;
        this.reservedQuantity += quantity;
        this.updatedAt = OffsetDateTime.now();
    }

    /**
     * Returns reserved stock to the available pool, e.g. when the order that
     * held it is cancelled or the reservation lapses.
     */
    public void releaseReservation(int quantity) {
        requirePositive(quantity);
        requireReserved(quantity);

        this.reservedQuantity -= quantity;
        this.availableQuantity += quantity;
        this.updatedAt = OffsetDateTime.now();
    }

    /**
     * Consumes reserved stock: the units leave the warehouse for good, so they
     * do not return to the available pool.
     */
    public void confirmReservation(int quantity) {
        requirePositive(quantity);
        requireReserved(quantity);

        this.reservedQuantity -= quantity;
        this.updatedAt = OffsetDateTime.now();
    }

    private void requireReserved(int quantity) {
        if (quantity > this.reservedQuantity) {
            throw new InvalidStockQuantityException(
                    "Cannot act on %d reserved units, only %d are reserved"
                            .formatted(quantity, this.reservedQuantity)
            );
        }
    }

    private void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new InvalidStockQuantityException(
                    "Quantity must be greater than zero: " + quantity
            );
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getWarehouseId() {
        return warehouseId;
    }

    public UUID getProductVariantId() {
        return productVariantId;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getReservedQuantity() {
        return reservedQuantity;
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
