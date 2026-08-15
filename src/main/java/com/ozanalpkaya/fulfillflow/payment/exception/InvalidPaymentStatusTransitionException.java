package com.ozanalpkaya.fulfillflow.payment.exception;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;

import java.util.UUID;

public class InvalidPaymentStatusTransitionException extends RuntimeException {

    private final UUID paymentId;
    private final PaymentStatus currentStatus;
    private final PaymentStatus targetStatus;

    public InvalidPaymentStatusTransitionException(
            UUID paymentId,
            PaymentStatus currentStatus,
            PaymentStatus targetStatus
    ) {
        super(
                "Payment %s cannot move from %s to %s. Allowed: %s".formatted(
                        paymentId,
                        currentStatus,
                        targetStatus,
                        currentStatus.allowedNextStates()
                )
        );

        this.paymentId = paymentId;
        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentStatus getCurrentStatus() {
        return currentStatus;
    }

    public PaymentStatus getTargetStatus() {
        return targetStatus;
    }
}
