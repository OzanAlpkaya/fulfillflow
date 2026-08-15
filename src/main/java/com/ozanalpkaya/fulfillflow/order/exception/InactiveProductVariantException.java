package com.ozanalpkaya.fulfillflow.order.exception;

import java.util.UUID;

/**
 * Raised when a line names a variant that is itself inactive, or whose parent
 * product is not ACTIVE — an inactive product cannot be ordered through any of
 * its variants.
 */
public class InactiveProductVariantException extends RuntimeException {

    public InactiveProductVariantException(
            UUID productVariantId,
            String sku,
            String reason
    ) {
        super("Product variant %s (%s) cannot be ordered: %s"
                .formatted(productVariantId, sku, reason));
    }
}
