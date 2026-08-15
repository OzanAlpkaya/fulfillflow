package com.ozanalpkaya.fulfillflow.payment.exception;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;

import java.util.UUID;

/**
 * A review decision was submitted for a payment that is not waiting on one.
 */
public class PaymentNotUnderReviewException extends RuntimeException {

    private final UUID paymentId;
    private final PaymentStatus currentStatus;

    public PaymentNotUnderReviewException(
            UUID paymentId,
            PaymentStatus currentStatus
    ) {
        super(
                "Payment %s is %s, not %s — there is nothing to review"
                        .formatted(
                                paymentId,
                                currentStatus,
                                PaymentStatus.PENDING_REVIEW
                        )
        );

        this.paymentId = paymentId;
        this.currentStatus = currentStatus;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public PaymentStatus getCurrentStatus() {
        return currentStatus;
    }
}
