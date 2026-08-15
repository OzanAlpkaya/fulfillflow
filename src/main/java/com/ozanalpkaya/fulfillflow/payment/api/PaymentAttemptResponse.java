package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttempt;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttemptOutcome;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentAttemptResponse(
        UUID id,
        int attemptNo,
        PaymentAttemptOutcome outcome,
        String providerReference,
        String providerCode,
        String message,
        OffsetDateTime createdAt
) {

    public static PaymentAttemptResponse from(PaymentAttempt attempt) {
        return new PaymentAttemptResponse(
                attempt.getId(),
                attempt.getAttemptNo(),
                attempt.getOutcome(),
                attempt.getProviderReference(),
                attempt.getProviderCode(),
                attempt.getMessage(),
                attempt.getCreatedAt()
        );
    }
}
