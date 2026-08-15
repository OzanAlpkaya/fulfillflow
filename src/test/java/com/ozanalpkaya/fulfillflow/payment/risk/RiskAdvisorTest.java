package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskDecision;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRecommendation;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRule;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmClient;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmCompletion;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmPrompt;
import com.ozanalpkaya.fulfillflow.shared.ai.LlmUnavailableException;

import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The acceptance criteria for the LLM layer, verified with a mock client:
 * only the middle band reaches a model, and nothing the model says is ever
 * applied on its own.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RiskAdvisorTest {

    private static final UUID PAYMENT_ID = UUID.randomUUID();

    @Mock
    private LlmClient llmClient;

    private RiskAdvisor advisor;

    @BeforeEach
    void setUp() {
        advisor = new RiskAdvisor(llmClient, new ObjectMapper());

        when(llmClient.enabled()).thenReturn(true);
        when(llmClient.model()).thenReturn("test-model");
    }

    private RiskContext context() {
        return new RiskContext(
                new BigDecimal("2500.00"),
                "TR",
                "DE",
                Duration.ofDays(2),
                4,
                1
        );
    }

    private RiskScore scoreIn(RiskBand band) {
        return new RiskScore(
                new BigDecimal("0.550"),
                band,
                List.of(new FiredRule(
                        RiskRule.BILLING_SHIPPING_COUNTRY_MISMATCH,
                        new BigDecimal("0.250"),
                        "Billing country TR does not match shipping country DE"
                ))
        );
    }

    private void givenTheModelReplies(String text) {
        when(llmClient.complete(any(LlmPrompt.class)))
                .thenReturn(new LlmCompletion("test-model", text));
    }

    // --- the band gate ------------------------------------------------------

    @Test
    void aLowScoreNeverReachesTheModel() {
        Optional<RiskAdvice> advice =
                advisor.advise(scoreIn(RiskBand.LOW), context(), "TRY");

        assertThat(advice).isEmpty();
        verify(llmClient, never()).complete(any());
    }

    @Test
    void aHighScoreNeverReachesTheModel() {
        Optional<RiskAdvice> advice =
                advisor.advise(scoreIn(RiskBand.HIGH), context(), "TRY");

        assertThat(advice).isEmpty();
        verify(llmClient, never()).complete(any());
    }

    @Test
    void onlyTheMiddleBandReachesTheModel() {
        givenTheModelReplies(
                "{\"recommendation\":\"HOLD\",\"explanation\":\"Mixed signals.\"}"
        );

        Optional<RiskAdvice> advice =
                advisor.advise(scoreIn(RiskBand.MEDIUM), context(), "TRY");

        verify(llmClient).complete(any(LlmPrompt.class));
        assertThat(advice).isPresent();
        assertThat(advice.get().recommendation())
                .isEqualTo(RiskRecommendation.HOLD);
        assertThat(advice.get().explanation()).isEqualTo("Mixed signals.");
    }

    @Test
    void aDisabledClientIsNeverCalledEvenForTheMiddleBand() {
        when(llmClient.enabled()).thenReturn(false);

        Optional<RiskAdvice> advice =
                advisor.advise(scoreIn(RiskBand.MEDIUM), context(), "TRY");

        assertThat(advice).isEmpty();
        verify(llmClient, never()).complete(any());
    }

    // --- degrading gracefully -----------------------------------------------

    @Test
    void aTimeoutLeavesTheAssessmentWithoutARecommendation() {
        when(llmClient.complete(any(LlmPrompt.class)))
                .thenThrow(new LlmUnavailableException("timed out after PT20S"));

        RiskAdvice advice = advisor
                .advise(scoreIn(RiskBand.MEDIUM), context(), "TRY")
                .orElseThrow();

        assertThat(advice.hasRecommendation()).isFalse();
        assertThat(advice.explanation()).contains("timed out");
    }

    @Test
    void anUnreadableReplyIsNotGuessedAt() {
        givenTheModelReplies("I think this one is probably fine, honestly.");

        RiskAdvice advice = advisor
                .advise(scoreIn(RiskBand.MEDIUM), context(), "TRY")
                .orElseThrow();

        assertThat(advice.hasRecommendation()).isFalse();
    }

    @Test
    void anUnknownRecommendationIsNotGuessedAt() {
        givenTheModelReplies(
                "{\"recommendation\":\"MAYBE\",\"explanation\":\"Unsure.\"}"
        );

        RiskAdvice advice = advisor
                .advise(scoreIn(RiskBand.MEDIUM), context(), "TRY")
                .orElseThrow();

        assertThat(advice.hasRecommendation()).isFalse();
    }

    @Test
    void jsonWrappedInProseIsStillRead() {
        givenTheModelReplies("""
                Here is my assessment:
                ```json
                {"recommendation": "DECLINE", "explanation": "Country mismatch."}
                ```
                """);

        RiskAdvice advice = advisor
                .advise(scoreIn(RiskBand.MEDIUM), context(), "TRY")
                .orElseThrow();

        assertThat(advice.recommendation())
                .isEqualTo(RiskRecommendation.DECLINE);
    }

    // --- what the model is told ---------------------------------------------

    @Test
    void thePromptCarriesTheFiredRulesAndNoCustomerIdentity() {
        givenTheModelReplies(
                "{\"recommendation\":\"HOLD\",\"explanation\":\"ok\"}"
        );

        advisor.advise(scoreIn(RiskBand.MEDIUM), context(), "TRY");

        ArgumentCaptor<LlmPrompt> prompt =
                ArgumentCaptor.forClass(LlmPrompt.class);
        verify(llmClient).complete(prompt.capture());

        assertThat(prompt.getValue().user())
                .contains("BILLING_SHIPPING_COUNTRY_MISMATCH")
                .contains("2500.00")
                .contains("TRY");
        assertThat(prompt.getValue().user().toLowerCase())
                .as("no names, emails or street addresses go to the model")
                .doesNotContain("@")
                .doesNotContain("email");
    }

    // --- never applied automatically ----------------------------------------

    @Test
    void applyingAdviceLeavesTheHeuristicDecisionUntouched() {
        RiskAssessment assessment = RiskAssessment.create(
                PAYMENT_ID,
                new BigDecimal("0.550"),
                RiskBand.MEDIUM
        );

        RiskAdvice.of("test-model", RiskRecommendation.APPROVE, "Looks fine.")
                .applyTo(assessment);

        assertThat(assessment.getDecision())
                .as("an APPROVE recommendation must not approve anything")
                .isEqualTo(RiskDecision.MANUAL_REVIEW);
        assertThat(assessment.getLlmRecommendation())
                .isEqualTo(RiskRecommendation.APPROVE);
        assertThat(assessment.isLlmInvoked()).isTrue();
    }

    @Test
    void anUnavailableModelStillMarksThatItWasAsked() {
        RiskAssessment assessment = RiskAssessment.create(
                PAYMENT_ID,
                new BigDecimal("0.550"),
                RiskBand.MEDIUM
        );

        RiskAdvice.unavailable("test-model", "timed out").applyTo(assessment);

        assertThat(assessment.isLlmInvoked()).isTrue();
        assertThat(assessment.getLlmRecommendation()).isNull();
        assertThat(assessment.getLlmExplanation()).contains("timed out");
    }
}
