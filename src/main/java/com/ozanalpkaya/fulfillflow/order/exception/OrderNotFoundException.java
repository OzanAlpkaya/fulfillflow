package com.ozanalpkaya.fulfillflow.order.exception;

import java.util.UUID;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID orderId) {
        super("Order not found: " + orderId);
    }

    public OrderNotFoundException(String orderNo) {
        super("Order not found: " + orderNo);
    }
}
