package com.ozanalpkaya.fulfillflow.payment.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The payment lifecycle, with the transitions that are legal between its states.
 *
 * <p>{@code PENDING_REVIEW} is not in ROADMAP's status list, but the risk
 * assessment section requires it: an LLM recommendation is never applied on its
 * own, so a payment the heuristic could not decide waits here for a human.
 *
 * <p>{@code REFUNDED} and {@code PARTIALLY_REFUNDED} are defined now and
 * unreachable until Sprint 14, for the same reason {@link
 * com.ozanalpkaya.fulfillflow.order.domain.OrderStatus} defined all seven states
 * in Sprint 3 — the database {@code CHECK} constraint does not have to be
 * widened later.
 */
public enum PaymentStatus {

    PENDING,
    PENDING_REVIEW,
    AUTHORIZED,
    CAPTURED,
    FAILED,
    CANCELLED,
    REFUNDED,
    PARTIALLY_REFUNDED;

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED_TRANSITIONS;

    static {
        EnumMap<PaymentStatus, Set<PaymentStatus>> transitions =
                new EnumMap<>(PaymentStatus.class);

        // A fresh payment either goes straight to the provider, or is held back
        // by the risk assessment for review or an outright decline.
        transitions.put(
                PENDING,
                EnumSet.of(PENDING_REVIEW, AUTHORIZED, FAILED, CANCELLED)
        );

        // Only a reviewer moves a held payment, in either direction.
        transitions.put(
                PENDING_REVIEW,
                EnumSet.of(AUTHORIZED, FAILED, CANCELLED)
        );

        transitions.put(AUTHORIZED, EnumSet.of(CAPTURED, FAILED, CANCELLED));

        // Sprint 14 refunds a captured payment
        transitions.put(CAPTURED, EnumSet.of(REFUNDED, PARTIALLY_REFUNDED));
        transitions.put(PARTIALLY_REFUNDED, EnumSet.of(REFUNDED));

        transitions.put(FAILED, EnumSet.noneOf(PaymentStatus.class));
        transitions.put(CANCELLED, EnumSet.noneOf(PaymentStatus.class));
        transitions.put(REFUNDED, EnumSet.noneOf(PaymentStatus.class));

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    public boolean canTransitionTo(PaymentStatus target) {
        return ALLOWED_TRANSITIONS.get(this).contains(target);
    }

    public Set<PaymentStatus> allowedNextStates() {
        return Collections.unmodifiableSet(ALLOWED_TRANSITIONS.get(this));
    }

    public boolean isTerminal() {
        return ALLOWED_TRANSITIONS.get(this).isEmpty();
    }

    /**
     * Whether a payment in this state stops the order being paid again.
     *
     * <p>Must stay in step with the {@code uk_payments_one_open_per_order}
     * partial index, which is what actually enforces it under concurrency.
     */
    public boolean blocksFurtherPayment() {
        return this != FAILED && this != CANCELLED;
    }

    /** Whether the payment is waiting on someone rather than on the provider. */
    public boolean awaitsReview() {
        return this == PENDING_REVIEW;
    }
}
