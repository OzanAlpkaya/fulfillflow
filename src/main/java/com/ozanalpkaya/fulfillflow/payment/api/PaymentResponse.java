package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The method token is deliberately absent: it identifies the customer's
 * instrument and nothing outside this module needs it back.
 */
public record PaymentResponse(
        UUID id,
        UUID orderId,
        UUID customerId,
        String reference,
        PaymentStatus status,
        PaymentMethod method,
        BigDecimal amount,
        String currency,
        List<PaymentAttemptResponse> attempts,
        OffsetDateTime authorizedAt,
        OffsetDateTime capturedAt,
        OffsetDateTime failedAt,
        String failureReason,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getCustomerId(),
                payment.getReference(),
                payment.getStatus(),
                payment.getMethod(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getAttempts()
                        .stream()
                        .map(PaymentAttemptResponse::from)
                        .toList(),
                payment.getAuthorizedAt(),
                payment.getCapturedAt(),
                payment.getFailedAt(),
                payment.getFailureReason(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }
}
