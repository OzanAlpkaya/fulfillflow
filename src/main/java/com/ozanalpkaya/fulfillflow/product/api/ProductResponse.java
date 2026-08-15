package com.ozanalpkaya.fulfillflow.product.api;

import com.ozanalpkaya.fulfillflow.product.domain.Product;
import com.ozanalpkaya.fulfillflow.product.domain.ProductStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        String description,
        String brand,
        ProductStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        List<ProductVariantResponse> variants
) {

    public static ProductResponse from(
            Product product,
            List<ProductVariantResponse> variants
    ) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getBrand(),
                product.getStatus(),
                product.getCreatedAt(),
                product.getUpdatedAt(),
                variants
        );
    }
}
