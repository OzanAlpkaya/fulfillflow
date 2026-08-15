package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

public class InventoryItemNotFoundException extends RuntimeException {

    public InventoryItemNotFoundException(UUID inventoryItemId) {
        super("Inventory item not found: " + inventoryItemId);
    }

    public InventoryItemNotFoundException(
            UUID warehouseId,
            UUID productVariantId
    ) {
        super("Inventory item not found for warehouse "
                + warehouseId
                + " and product variant "
                + productVariantId);
    }
}
