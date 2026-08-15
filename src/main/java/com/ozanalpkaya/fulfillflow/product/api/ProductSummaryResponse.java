package com.ozanalpkaya.fulfillflow.product.api;

import com.ozanalpkaya.fulfillflow.product.domain.Product;
import com.ozanalpkaya.fulfillflow.product.domain.ProductStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ProductSummaryResponse(
        UUID id,
        String name,
        String brand,
        ProductStatus status,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static ProductSummaryResponse from(Product product) {
        return new ProductSummaryResponse(
                product.getId(),
                product.getName(),
                product.getBrand(),
                product.getStatus(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
