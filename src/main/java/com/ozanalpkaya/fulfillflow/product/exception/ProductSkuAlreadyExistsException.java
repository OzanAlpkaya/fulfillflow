package com.ozanalpkaya.fulfillflow.product.exception;

public class ProductSkuAlreadyExistsException extends RuntimeException {

    public ProductSkuAlreadyExistsException(String sku) {
        super("Product variant SKU already exists: " + sku);
    }
}
