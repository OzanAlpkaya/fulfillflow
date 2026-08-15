package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

/**
 * Thrown when a stock change lost the optimistic-locking race repeatedly and the
 * bounded retry budget ran out.
 */
public class InventoryConcurrentUpdateException extends RuntimeException {

    public InventoryConcurrentUpdateException(
            UUID inventoryItemId,
            int attempts,
            Throwable cause
    ) {
        super("Concurrent update conflict on inventory item "
                + inventoryItemId
                + " after "
                + attempts
                + " attempts", cause);
    }
}
