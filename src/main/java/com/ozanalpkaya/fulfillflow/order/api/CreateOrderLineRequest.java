package com.ozanalpkaya.fulfillflow.order.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

/**
 * Note there is no price field: the price is taken from the catalogue when the
 * order is created, so a client can never influence what an order costs.
 */
public record CreateOrderLineRequest(

        @NotNull
        UUID productVariantId,

        @Positive
        int quantity

) {
}
