package com.ozanalpkaya.fulfillflow.order.api;

import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * List projection. Deliberately does not expose the order's lines, so listing
 * orders never touches the lazily loaded item collection.
 */
public record OrderSummaryResponse(
        UUID id,
        String orderNo,
        UUID customerId,
        OrderStatus status,
        String currency,
        BigDecimal totalAmount,
        OffsetDateTime createdAt
) {

    public static OrderSummaryResponse from(Order order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNo(),
                order.getCustomerId(),
                order.getStatus(),
                order.getCurrency(),
                order.getTotalAmount(),
                order.getCreatedAt()
        );
    }
}
