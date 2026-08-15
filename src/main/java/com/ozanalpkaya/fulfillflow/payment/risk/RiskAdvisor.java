package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskRecommendation;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmClient;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmCompletion;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmPrompt;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmUnavailableException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Optional;

/**
 * The optional second opinion on an ambiguous risk score.
 *
 * <p>Three things this class guarantees, all of them acceptance criteria:
 *
 * <ol>
 *   <li><strong>The model is only consulted for the middle band.</strong> The
 *       guard lives here rather than at the call site, so a {@code LOW} or
 *       {@code HIGH} score cannot reach a model by any path.
 *   <li><strong>Nothing is applied automatically.</strong> This produces advice
 *       as a value; it has no way to change a decision, and a payment that
 *       reached this class is already on its way to review.
 *   <li><strong>Failure is not an error.</strong> A disabled client, a timeout,
 *       an oversized prompt or unreadable output all leave the heuristic
 *       assessment intact and complete.
 * </ol>
 */
@Component
public class RiskAdvisor {

    private static final Logger log = LoggerFactory.getLogger(RiskAdvisor.class);

    private static final String SYSTEM_PROMPT = """
            You are a payment risk analyst for an order fulfilment platform.

            You will be given the deterministic risk rules that fired for one \
            payment. Explain in two or three sentences what the combination of \
            signals suggests, then give a recommendation.

            Reply with a single JSON object and nothing else:
            {"recommendation": "APPROVE|HOLD|DECLINE", "explanation": "..."}

            Your recommendation is advice for a human reviewer. It is never \
            applied automatically, so prefer HOLD when the evidence is thin.""";

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    public RiskAdvisor(LlmClient llmClient, ObjectMapper objectMapper) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
    }

    /**
     * @return empty when no model was consulted at all — either the score was
     *         not ambiguous or no client is configured
     */
    public Optional<RiskAdvice> advise(
            RiskScore score,
            RiskContext context,
            String currency
    ) {
        if (!score.warrantsLlmAdvice()) {
            // A decided score is decided. Not a call worth making.
            return Optional.empty();
        }

        if (!llmClient.enabled()) {
            log.debug(
                    "Score {} is in the review band but no LLM is configured",
                    score.score()
            );

            return Optional.empty();
        }

        try {
            LlmCompletion completion = llmClient.complete(new LlmPrompt(
                    SYSTEM_PROMPT,
                    buildEvidence(score, context, currency)
            ));

            return Optional.of(read(completion));
        } catch (LlmUnavailableException unavailable) {
            log.warn("Risk advice unavailable: {}", unavailable.getMessage());

            return Optional.of(RiskAdvice.unavailable(
                    llmClient.model(),
                    unavailable.getMessage()
            ));
        }
    }

    /**
     * Only the fired rules and a few numbers — no names, emails or street
     * addresses. The model does not need to know who the customer is to comment
     * on the shape of the evidence.
     */
    private String buildEvidence(
            RiskScore score,
            RiskContext context,
            String currency
    ) {
        StringBuilder evidence = new StringBuilder()
                .append("Heuristic score: ").append(score.score())
                .append(" (band ").append(score.band()).append(")\n")
                .append("Order total: ").append(context.orderAmount())
                .append(' ').append(currency).append('\n')
                .append("Account age: ").append(context.customerAge()).append('\n')
                .append("Orders in the velocity window: ")
                .append(context.ordersInWindow()).append('\n')
                .append("Consecutive declines on this instrument: ")
                .append(context.consecutiveDeclines()).append('\n')
                .append("Billing country: ")
                .append(orUnknown(context.billingCountry())).append('\n')
                .append("Shipping country: ")
                .append(orUnknown(context.shippingCountry())).append('\n')
                .append("\nRules that fired:\n");

        if (score.firedRules().isEmpty()) {
            evidence.append("- none\n");
        }

        score.firedRules().forEach(fired -> evidence
                .append("- ").append(fired.rule())
                .append(" (weight ").append(fired.weight()).append("): ")
                .append(fired.detail()).append('\n'));

        return evidence.toString();
    }

    private String orUnknown(String value) {
        return value == null ? "unknown" : value;
    }

    /**
     * Reads defensively. Anything that is not a recognisable recommendation
     * comes back as unavailable rather than as a guess — showing a reviewer a
     * mis-parsed recommendation is worse than showing none.
     */
    private RiskAdvice read(LlmCompletion completion) {
        try {
            JsonNode json = objectMapper.readTree(extractJson(completion.text()));

            RiskRecommendation recommendation = RiskRecommendation.valueOf(
                    json.path("recommendation")
                            .asText()
                            .trim()
                            .toUpperCase(Locale.ROOT)
            );

            return RiskAdvice.of(
                    completion.model(),
                    recommendation,
                    json.path("explanation").asText().trim()
            );
        } catch (RuntimeException malformed) {
            log.warn(
                    "Could not read the model's risk advice: {}",
                    malformed.getMessage()
            );

            return RiskAdvice.unavailable(
                    completion.model(),
                    "the model's reply could not be read"
            );
        }
    }

    /** Tolerates the model wrapping its JSON in prose or a code fence. */
    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');

        if (start < 0 || end <= start) {
            throw new IllegalArgumentException("no JSON object in the reply");
        }

        return text.substring(start, end + 1);
    }
}
