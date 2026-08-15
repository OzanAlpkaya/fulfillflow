package com.ozanalpkaya.fulfillflow.payment.provider;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttemptOutcome;

/**
 * What the provider said, in terms this module owns.
 *
 * <p>A provider never throws for a business outcome — a decline is a result, not
 * an exception. Transport failures are results too ({@code TIMEOUT},
 * {@code ERROR}), so the caller always has something to record as an attempt.
 */
public record AuthorizationResult(
        PaymentAttemptOutcome outcome,
        String providerReference,
        String providerCode,
        String message
) {

    public static AuthorizationResult authorized(String providerReference) {
        return new AuthorizationResult(
                PaymentAttemptOutcome.AUTHORIZED,
                providerReference,
                "approved",
                "Authorized by provider"
        );
    }

    public static AuthorizationResult declined(String code, String message) {
        return new AuthorizationResult(
                PaymentAttemptOutcome.DECLINED,
                null,
                code,
                message
        );
    }

    public static AuthorizationResult timedOut(String message) {
        return new AuthorizationResult(
                PaymentAttemptOutcome.TIMEOUT,
                null,
                "timeout",
                message
        );
    }

    public static AuthorizationResult error(String code, String message) {
        return new AuthorizationResult(
                PaymentAttemptOutcome.ERROR,
                null,
                code,
                message
        );
    }

    public boolean successful() {
        return outcome.successful();
    }
}
