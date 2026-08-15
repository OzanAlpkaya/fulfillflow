package com.ozanalpkaya.fulfillflow.inventory.api;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InventoryItemResponse(
        UUID id,
        UUID warehouseId,
        UUID productVariantId,
        int availableQuantity,
        int reservedQuantity,
        long version,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static InventoryItemResponse from(InventoryItem item) {
        return new InventoryItemResponse(
                item.getId(),
                item.getWarehouseId(),
                item.getProductVariantId(),
                item.getAvailableQuantity(),
                item.getReservedQuantity(),
                item.getVersion(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
