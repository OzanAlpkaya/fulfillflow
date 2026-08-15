package com.ozanalpkaya.fulfillflow.inventory.application;

import java.util.UUID;

public record StockChangeCommand(
        UUID inventoryItemId,
        int quantity,
        String reference,
        String note
) {
}
