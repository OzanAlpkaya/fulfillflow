package com.ozanalpkaya.fulfillflow.product.application;

import com.ozanalpkaya.fulfillflow.product.domain.Product;
import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;

import java.util.List;

public record CreatedProduct(
        Product product,
        List<ProductVariant> variants
) {
}
