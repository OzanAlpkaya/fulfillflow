package com.ozanalpkaya.fulfillflow.payment.exception;

import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.util.UUID;

/**
 * Payment was attempted on an order that has not reserved its stock, or has
 * already moved past the point where paying means anything.
 */
public class OrderNotPayableException extends RuntimeException {

    private final UUID orderId;
    private final OrderStatus currentStatus;

    public OrderNotPayableException(UUID orderId, OrderStatus currentStatus) {
        super(
                "Order %s cannot be paid while it is %s; it must be %s"
                        .formatted(
                                orderId,
                                currentStatus,
                                OrderStatus.INVENTORY_RESERVED
                        )
        );

        this.orderId = orderId;
        this.currentStatus = currentStatus;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public OrderStatus getCurrentStatus() {
        return currentStatus;
    }
}
