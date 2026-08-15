package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * What the heuristic layer decided to do with the payment.
 *
 * <p>This is produced by the deterministic rules alone. An LLM recommendation is
 * recorded next to it but never replaces it — {@code MANUAL_REVIEW} stays
 * {@code MANUAL_REVIEW} no matter what the model said.
 */
public enum RiskDecision {

    AUTO_APPROVE,
    MANUAL_REVIEW,
    AUTO_DECLINE
}
