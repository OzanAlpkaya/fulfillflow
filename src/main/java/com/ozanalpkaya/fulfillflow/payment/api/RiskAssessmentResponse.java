package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskDecision;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRecommendation;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * The heuristic result and, separately, whatever the model had to say.
 *
 * <p>They are kept visibly apart in the response for the same reason they are
 * kept apart in the domain: {@code decision} is what the system did,
 * {@code llmRecommendation} is only a suggestion someone may read.
 */
public record RiskAssessmentResponse(
        UUID id,
        UUID paymentId,
        BigDecimal score,
        RiskBand band,
        RiskDecision decision,
        List<FiredRuleResponse> firedRules,
        boolean llmInvoked,
        RiskRecommendation llmRecommendation,
        String llmExplanation,
        String llmModel,
        OffsetDateTime createdAt
) {

    public record FiredRuleResponse(
            String rule,
            String description,
            BigDecimal weight,
            String detail
    ) {
    }

    public static RiskAssessmentResponse from(RiskAssessment assessment) {
        return new RiskAssessmentResponse(
                assessment.getId(),
                assessment.getPaymentId(),
                assessment.getScore(),
                assessment.getBand(),
                assessment.getDecision(),
                assessment.getFiredRules()
                        .stream()
                        .map(fired -> new FiredRuleResponse(
                                fired.getRule().name(),
                                fired.getRule().getDescription(),
                                fired.getWeight(),
                                fired.getDetail()
                        ))
                        .toList(),
                assessment.isLlmInvoked(),
                assessment.getLlmRecommendation(),
                assessment.getLlmExplanation(),
                assessment.getLlmModel(),
                assessment.getCreatedAt()
        );
    }
}
