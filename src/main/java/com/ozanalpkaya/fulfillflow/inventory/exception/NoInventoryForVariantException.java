package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

/**
 * Raised when a line asks for a variant that no single warehouse can cover in
 * full — either because it is stocked nowhere, or because the quantity is spread
 * across warehouses. Splitting a line across warehouses is a shipment concern
 * (Sprint 11), so it is refused here rather than partially reserved.
 */
public class NoInventoryForVariantException extends RuntimeException {

    private final UUID productVariantId;
    private final int requestedQuantity;

    public NoInventoryForVariantException(
            UUID productVariantId,
            int requestedQuantity
    ) {
        super("No warehouse can cover %d units of product variant %s"
                .formatted(requestedQuantity, productVariantId));

        this.productVariantId = productVariantId;
        this.requestedQuantity = requestedQuantity;
    }

    public UUID getProductVariantId() {
        return productVariantId;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }
}
