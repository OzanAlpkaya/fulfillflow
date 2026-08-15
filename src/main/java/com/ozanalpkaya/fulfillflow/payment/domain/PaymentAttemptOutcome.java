package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * What the provider did with one authorization attempt.
 *
 * <p>{@code DECLINED} is the provider saying no; {@code TIMEOUT} and
 * {@code ERROR} are the provider failing to answer at all. They are kept apart
 * because only the first is a statement about the customer — the risk
 * heuristic's "consecutive failed attempts" rule counts declines, not outages.
 */
public enum PaymentAttemptOutcome {

    AUTHORIZED,
    DECLINED,
    TIMEOUT,
    ERROR;

    public boolean successful() {
        return this == AUTHORIZED;
    }

    /** Whether the provider actually rejected the instrument. */
    public boolean declinedByProvider() {
        return this == DECLINED;
    }
}
