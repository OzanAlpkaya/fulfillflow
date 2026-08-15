package com.ozanalpkaya.fulfillflow.order.application;

import java.util.UUID;

/**
 * A requested order line. Deliberately carries no price — the price is read from
 * the catalogue at creation time, never accepted from the caller.
 */
public record CreateOrderLineCommand(
        UUID productVariantId,
        int quantity
) {
}
