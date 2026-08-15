package com.ozanalpkaya.fulfillflow.order.api;

import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String orderNo,
        UUID customerId,
        OrderStatus status,
        String currency,
        BigDecimal totalAmount,
        List<OrderItemResponse> items,
        AddressResponse billingAddress,
        AddressResponse shippingAddress,
        OffsetDateTime cancelledAt,
        String cancellationReason,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderNo(),
                order.getCustomerId(),
                order.getStatus(),
                order.getCurrency(),
                order.getTotalAmount(),
                order.getItems()
                        .stream()
                        .map(OrderItemResponse::from)
                        .toList(),
                AddressResponse.from(order.getBillingAddress()),
                AddressResponse.from(order.getShippingAddress()),
                order.getCancelledAt(),
                order.getCancellationReason(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
