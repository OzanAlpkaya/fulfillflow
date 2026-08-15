package com.ozanalpkaya.fulfillflow.product.application;

import java.math.BigDecimal;

public record CreateVariantCommand(
        String sku,
        String name,
        BigDecimal price,
        String currency
) {
}
