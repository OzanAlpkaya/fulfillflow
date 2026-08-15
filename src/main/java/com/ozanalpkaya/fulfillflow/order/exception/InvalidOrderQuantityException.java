package com.ozanalpkaya.fulfillflow.order.exception;

public class InvalidOrderQuantityException extends RuntimeException {

    public InvalidOrderQuantityException(String sku, int quantity) {
        super("Quantity must be greater than zero for %s: %d"
                .formatted(sku, quantity));
    }
}
