package com.ozanalpkaya.fulfillflow.product.exception;

import java.util.UUID;

public class ProductVariantNotFoundException extends RuntimeException {

    public ProductVariantNotFoundException(
            UUID productId,
            UUID variantId
    ) {
        super(
                "Product variant not found for product %s: %s"
                        .formatted(productId, variantId)
        );
    }

    public ProductVariantNotFoundException(UUID variantId) {
        super("Product variant not found: %s".formatted(variantId));
    }
}
