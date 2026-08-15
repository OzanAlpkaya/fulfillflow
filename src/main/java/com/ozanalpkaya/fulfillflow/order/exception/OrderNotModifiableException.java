package com.ozanalpkaya.fulfillflow.order.exception;

import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.util.UUID;

public class OrderNotModifiableException extends RuntimeException {

    public OrderNotModifiableException(UUID orderId, OrderStatus status) {
        super("Order %s can no longer be modified, it is %s"
                .formatted(orderId, status));
    }
}
