package com.ozanalpkaya.fulfillflow.inventory.application;

import java.util.UUID;

public record ReserveStockLine(
        UUID productVariantId,
        int quantity
) {
}
