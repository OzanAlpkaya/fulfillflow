package com.ozanalpkaya.fulfillflow.order.exception;

import java.util.UUID;

public class DuplicateOrderLineException extends RuntimeException {

    public DuplicateOrderLineException(UUID productVariantId, String sku) {
        super("Product variant %s (%s) appears more than once in the order"
                .formatted(productVariantId, sku));
    }
}
