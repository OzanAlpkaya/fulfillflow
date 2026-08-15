package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRecommendation;

/**
 * What the model said about a mid-band score, as a value.
 *
 * <p>A value rather than a mutation so the call that produces it can happen
 * outside any database transaction — and so {@link RiskAdvisor} can be tested
 * without persistence.
 *
 * @param recommendation null when the model was asked but could not answer
 */
public record RiskAdvice(
        String model,
        RiskRecommendation recommendation,
        String explanation
) {

    public static RiskAdvice of(
            String model,
            RiskRecommendation recommendation,
            String explanation
    ) {
        return new RiskAdvice(model, recommendation, explanation);
    }

    public static RiskAdvice unavailable(String model, String reason) {
        return new RiskAdvice(model, null, reason);
    }

    public boolean hasRecommendation() {
        return recommendation != null;
    }

    /**
     * Writes this onto the assessment. Touches only the advisory fields — the
     * heuristic's decision is not this object's business.
     */
    public void applyTo(RiskAssessment assessment) {
        if (hasRecommendation()) {
            assessment.recordLlmAdvice(model, recommendation, explanation);
        } else {
            assessment.recordLlmFailure(model, explanation);
        }
    }
}
