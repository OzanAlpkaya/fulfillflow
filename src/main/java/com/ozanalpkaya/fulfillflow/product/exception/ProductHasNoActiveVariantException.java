package com.ozanalpkaya.fulfillflow.product.exception;

import java.util.UUID;

public class ProductHasNoActiveVariantException extends RuntimeException {
    public ProductHasNoActiveVariantException(UUID productId) {
        super("Product cannot be activated because it has no active variants: " + productId);
    }
}
