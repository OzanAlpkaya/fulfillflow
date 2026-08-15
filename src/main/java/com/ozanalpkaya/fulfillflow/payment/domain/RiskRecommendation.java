package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * What the LLM suggested for a mid-band payment.
 *
 * <p>Advisory only. It is stored on the {@link RiskAssessment} for the reviewer
 * to read; nothing in the payment flow branches on it.
 */
public enum RiskRecommendation {

    APPROVE,
    HOLD,
    DECLINE
}
