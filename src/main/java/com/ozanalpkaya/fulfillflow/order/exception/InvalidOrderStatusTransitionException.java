package com.ozanalpkaya.fulfillflow.order.exception;

import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.util.UUID;

public class InvalidOrderStatusTransitionException extends RuntimeException {

    private final OrderStatus currentStatus;
    private final OrderStatus targetStatus;

    public InvalidOrderStatusTransitionException(
            UUID orderId,
            OrderStatus currentStatus,
            OrderStatus targetStatus
    ) {
        super("Order %s cannot move from %s to %s (allowed: %s)".formatted(
                orderId,
                currentStatus,
                targetStatus,
                currentStatus.allowedNextStates().isEmpty()
                        ? "none, it is a final state"
                        : currentStatus.allowedNextStates()
        ));

        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public OrderStatus getCurrentStatus() {
        return currentStatus;
    }

    public OrderStatus getTargetStatus() {
        return targetStatus;
    }
}
