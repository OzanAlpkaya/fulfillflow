package com.ozanalpkaya.fulfillflow.inventory.api;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InventoryMovementResponse(
        UUID id,
        InventoryMovementType movementType,
        int quantity,
        int availableQuantityAfter,
        int reservedQuantityAfter,
        String reference,
        String note,
        OffsetDateTime createdAt
) {

    public static InventoryMovementResponse from(InventoryMovement movement) {
        return new InventoryMovementResponse(
                movement.getId(),
                movement.getMovementType(),
                movement.getQuantity(),
                movement.getAvailableQuantityAfter(),
                movement.getReservedQuantityAfter(),
                movement.getReference(),
                movement.getNote(),
                movement.getCreatedAt()
        );
    }
}
