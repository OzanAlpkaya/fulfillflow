package com.ozanalpkaya.fulfillflow.product.application;

import com.ozanalpkaya.fulfillflow.product.domain.ProductStatus;
import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read model other modules use to check a product variant without reaching into
 * the product module's repository or entity.
 *
 * <p>{@code price} and {@code currency} are here so the order module can
 * snapshot them onto an order line at the moment the order is placed.
 *
 * @param orderable true only when the variant is active <em>and</em> its parent
 *                  product is ACTIVE — an inactive product cannot be ordered
 *                  through any of its variants
 */
public record ProductVariantSummary(
        UUID id,
        UUID productId,
        String sku,
        String name,
        BigDecimal price,
        String currency,
        boolean active,
        ProductStatus productStatus,
        boolean orderable
) {

    static ProductVariantSummary from(ProductVariant variant) {
        ProductStatus productStatus = variant.getProduct().getStatus();

        return new ProductVariantSummary(
                variant.getId(),
                variant.getProduct().getId(),
                variant.getSku(),
                variant.getName(),
                variant.getPrice(),
                variant.getCurrency(),
                variant.isActive(),
                productStatus,
                variant.isActive() && productStatus == ProductStatus.ACTIVE
        );
    }
}
