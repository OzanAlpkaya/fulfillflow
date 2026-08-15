package com.ozanalpkaya.fulfillflow.inventory.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

public record CreateInventoryItemRequest(

        @NotNull
        UUID warehouseId,

        @NotNull
        UUID productVariantId,

        @PositiveOrZero
        int initialQuantity

) {
}
