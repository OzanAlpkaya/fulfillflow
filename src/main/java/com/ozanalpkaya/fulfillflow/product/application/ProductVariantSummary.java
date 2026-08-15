package com.ozanalpkaya.fulfillflow.product.application;

import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;

import java.util.UUID;

/**
 * Read model other modules use to check a product variant without reaching into
 * the product module's repository or entity.
 */
public record ProductVariantSummary(
        UUID id,
        UUID productId,
        String sku,
        String name,
        boolean active
) {

    static ProductVariantSummary from(ProductVariant variant) {
        return new ProductVariantSummary(
                variant.getId(),
                variant.getProduct().getId(),
                variant.getSku(),
                variant.getName(),
                variant.isActive()
        );
    }
}
