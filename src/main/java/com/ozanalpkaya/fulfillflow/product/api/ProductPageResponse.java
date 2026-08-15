package com.ozanalpkaya.fulfillflow.product.api;

import org.springframework.data.domain.Page;

import java.util.List;

public record ProductPageResponse(
        List<ProductSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {

    public static ProductPageResponse from(
            Page<ProductSummaryResponse> productPage
    ) {
        return new ProductPageResponse(
                productPage.getContent(),
                productPage.getNumber(),
                productPage.getSize(),
                productPage.getTotalElements(),
                productPage.getTotalPages(),
                productPage.isFirst(),
                productPage.isLast()
        );
    }
}
