package com.ozanalpkaya.fulfillflow.inventory.application;

import java.util.UUID;

public record CreateInventoryItemCommand(
        UUID warehouseId,
        UUID productVariantId,
        int initialQuantity
) {
}
