package com.ozanalpkaya.fulfillflow.payment.exception;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;

import java.util.UUID;

/**
 * The order already has a payment that has not failed or been cancelled.
 *
 * <p>This is "the same order can't be paid twice". The service check produces
 * this; the partial unique index on {@code payments} is what stops two
 * concurrent requests from both passing it.
 */
public class PaymentAlreadyExistsException extends RuntimeException {

    private final UUID orderId;
    private final UUID existingPaymentId;
    private final PaymentStatus existingStatus;

    public PaymentAlreadyExistsException(
            UUID orderId,
            UUID existingPaymentId,
            PaymentStatus existingStatus
    ) {
        super(
                "Order %s already has payment %s in status %s".formatted(
                        orderId,
                        existingPaymentId,
                        existingStatus
                )
        );

        this.orderId = orderId;
        this.existingPaymentId = existingPaymentId;
        this.existingStatus = existingStatus;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getExistingPaymentId() {
        return existingPaymentId;
    }

    public PaymentStatus getExistingStatus() {
        return existingStatus;
    }
}
