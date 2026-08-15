package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

public class InsufficientStockException extends RuntimeException {

    private final UUID inventoryItemId;
    private final int availableQuantity;
    private final int requestedQuantity;

    public InsufficientStockException(
            UUID inventoryItemId,
            int availableQuantity,
            int requestedQuantity
    ) {
        super("Insufficient stock for inventory item "
                + inventoryItemId
                + ": available "
                + availableQuantity
                + ", requested "
                + requestedQuantity);

        this.inventoryItemId = inventoryItemId;
        this.availableQuantity = availableQuantity;
        this.requestedQuantity = requestedQuantity;
    }

    public UUID getInventoryItemId() {
        return inventoryItemId;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }
}
