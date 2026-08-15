package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

public class InventoryItemAlreadyExistsException extends RuntimeException {

    public InventoryItemAlreadyExistsException(
            UUID warehouseId,
            UUID productVariantId
    ) {
        super("Inventory item already exists for warehouse "
                + warehouseId
                + " and product variant "
                + productVariantId);
    }
}
