package com.ozanalpkaya.fulfillflow.inventory.api;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * @param availableQuantity the absolute quantity the stock count settled on,
 *                          not a delta
 */
public record StockAdjustmentRequest(

        @PositiveOrZero
        int availableQuantity,

        @Size(max = 100)
        String reference,

        @Size(max = 255)
        String note

) {
}
