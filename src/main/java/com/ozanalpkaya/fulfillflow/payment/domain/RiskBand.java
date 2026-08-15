package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * Where a risk score falls relative to the configured thresholds.
 *
 * <p>The band is what decides whether the LLM is consulted at all:
 * {@code MEDIUM} is the only ambiguous one, so it is the only one that ever
 * reaches the model.
 */
public enum RiskBand {

    LOW,
    MEDIUM,
    HIGH;

    /**
     * Whether a score in this band is ambiguous enough to be worth an
     * explanation from the LLM. {@code LOW} and {@code HIGH} are decided by the
     * heuristic alone and must never trigger a call.
     */
    public boolean warrantsLlmAdvice() {
        return this == MEDIUM;
    }

    public RiskDecision decision() {
        return switch (this) {
            case LOW -> RiskDecision.AUTO_APPROVE;
            case MEDIUM -> RiskDecision.MANUAL_REVIEW;
            case HIGH -> RiskDecision.AUTO_DECLINE;
        };
    }
}
