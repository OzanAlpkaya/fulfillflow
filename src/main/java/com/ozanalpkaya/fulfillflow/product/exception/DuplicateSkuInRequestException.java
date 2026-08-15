package com.ozanalpkaya.fulfillflow.product.exception;

public class DuplicateSkuInRequestException extends RuntimeException {

    public DuplicateSkuInRequestException(String sku) {
        super("Duplicate SKU in request: " + sku);
    }
}
