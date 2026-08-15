package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskDecision;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRule;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The heuristic layer on its own — no Spring, no database, and above all no
 * LLM. This is the test that has to keep passing with no API key.
 */
class RiskScorerTest {

    private final RiskProperties properties = new RiskProperties();
    private final RiskScorer scorer = new RiskScorer(properties);

    /** An established customer buying something cheap, nothing unusual. */
    private Ctx unremarkable() {
        return new Ctx();
    }

    /**
     * Builds a {@link RiskContext} that fires nothing, so each test only has to
     * state the one fact it is about.
     */
    private static final class Ctx {

        private BigDecimal amount = new BigDecimal("100.00");
        private String billingCountry = "TR";
        private String shippingCountry = "TR";
        private Duration customerAge = Duration.ofDays(365);
        private long ordersInWindow = 0;
        private int consecutiveDeclines = 0;

        Ctx amount(String amount) {
            this.amount = new BigDecimal(amount);
            return this;
        }

        Ctx countries(String billing, String shipping) {
            this.billingCountry = billing;
            this.shippingCountry = shipping;
            return this;
        }

        Ctx customerAge(Duration customerAge) {
            this.customerAge = customerAge;
            return this;
        }

        Ctx ordersInWindow(long ordersInWindow) {
            this.ordersInWindow = ordersInWindow;
            return this;
        }

        Ctx consecutiveDeclines(int consecutiveDeclines) {
            this.consecutiveDeclines = consecutiveDeclines;
            return this;
        }

        RiskContext build() {
            return new RiskContext(
                    amount,
                    billingCountry,
                    shippingCountry,
                    customerAge,
                    ordersInWindow,
                    consecutiveDeclines
            );
        }
    }

    // --- individual rules ---------------------------------------------------

    @Test
    void anUnremarkableOrderFiresNothingAndScoresZero() {
        RiskScore score = scorer.score(unremarkable().build());

        assertThat(score.firedRules()).isEmpty();
        assertThat(score.score()).isEqualByComparingTo("0.000");
        assertThat(score.band()).isEqualTo(RiskBand.LOW);
        assertThat(score.decision()).isEqualTo(RiskDecision.AUTO_APPROVE);
    }

    @Test
    void aLargeOrderFiresTheHighAmountRule() {
        RiskScore score = scorer.score(
                unremarkable().amount("5000.00").build()
        );

        assertThat(score.firedRules())
                .extracting(FiredRule::rule)
                .containsExactly(RiskRule.HIGH_ORDER_AMOUNT);
        assertThat(score.score()).isEqualByComparingTo("0.250");
    }

    @Test
    void theHighAmountRuleIsInclusiveOfItsThreshold() {
        assertThat(scorer.score(unremarkable().amount("4999.99").build())
                .firedRules()).isEmpty();
        assertThat(scorer.score(unremarkable().amount("5000.00").build())
                .firedRules()).hasSize(1);
    }

    @Test
    void manyOrdersInTheWindowFireTheVelocityRule() {
        RiskScore score = scorer.score(
                unremarkable().ordersInWindow(3).build()
        );

        assertThat(score.firedRules())
                .extracting(FiredRule::rule)
                .containsExactly(RiskRule.CUSTOMER_ORDER_VELOCITY);
        assertThat(score.score()).isEqualByComparingTo("0.300");
    }

    @Test
    void oneOrderShortOfTheVelocityThresholdFiresNothing() {
        assertThat(scorer.score(unremarkable().ordersInWindow(2).build())
                .firedRules()).isEmpty();
    }

    @Test
    void differentBillingAndShippingCountriesFireTheMismatchRule() {
        RiskScore score = scorer.score(
                unremarkable().countries("TR", "DE").build()
        );

        assertThat(score.firedRules())
                .extracting(FiredRule::rule)
                .containsExactly(RiskRule.BILLING_SHIPPING_COUNTRY_MISMATCH);
        assertThat(score.score()).isEqualByComparingTo("0.250");
    }

    /**
     * Sprint 3's orders have no addresses at all. A missing address is not
     * evidence of anything, and treating it as a mismatch would score every
     * pre-Sprint-5 order as risky.
     */
    @Test
    void aMissingAddressIsNotAMismatch() {
        assertThat(scorer.score(unremarkable().countries(null, "DE").build())
                .firedRules()).isEmpty();
        assertThat(scorer.score(unremarkable().countries("TR", null).build())
                .firedRules()).isEmpty();
        assertThat(scorer.score(unremarkable().countries(null, null).build())
                .firedRules()).isEmpty();
    }

    @Test
    void consecutiveDeclinesFireTheFailedAttemptRule() {
        RiskScore score = scorer.score(
                unremarkable().consecutiveDeclines(2).build()
        );

        assertThat(score.firedRules())
                .extracting(FiredRule::rule)
                .containsExactly(RiskRule.CONSECUTIVE_FAILED_ATTEMPTS);
        assertThat(score.score()).isEqualByComparingTo("0.400");
    }

    @Test
    void oneDeclineIsNotYetASignal() {
        assertThat(scorer.score(unremarkable().consecutiveDeclines(1).build())
                .firedRules()).isEmpty();
    }

    @Test
    void aNewAccountPlacingALargeOrderFiresTheCombinationRule() {
        RiskScore score = scorer.score(unremarkable()
                .amount("1000.00")
                .customerAge(Duration.ofDays(1))
                .build());

        assertThat(score.firedRules())
                .extracting(FiredRule::rule)
                .containsExactly(RiskRule.NEW_CUSTOMER_HIGH_AMOUNT);
    }

    @Test
    void aNewAccountBuyingSomethingCheapFiresNothing() {
        assertThat(scorer.score(unremarkable()
                .amount("50.00")
                .customerAge(Duration.ofDays(1))
                .build()
        ).firedRules()).isEmpty();
    }

    @Test
    void anEstablishedAccountPlacingALargeOrderDoesNotFireTheCombinationRule() {
        assertThat(scorer.score(unremarkable()
                .amount("1000.00")
                .customerAge(Duration.ofDays(400))
                .build()
        ).firedRules()).isEmpty();
    }

    // --- combining ----------------------------------------------------------

    @Test
    void weightsOfEveryFiredRuleAreSummed() {
        RiskScore score = scorer.score(unremarkable()
                .ordersInWindow(3)
                .countries("TR", "DE")
                .build());

        assertThat(score.firedRules()).hasSize(2);
        assertThat(score.score())
                .as("0.300 velocity + 0.250 mismatch")
                .isEqualByComparingTo("0.550");
    }

    @Test
    void theScoreIsCappedAtOneWhenEveryRuleFires() {
        RiskScore score = scorer.score(unremarkable()
                .amount("9000.00")
                .customerAge(Duration.ofDays(1))
                .ordersInWindow(5)
                .consecutiveDeclines(3)
                .countries("TR", "DE")
                .build());

        assertThat(score.firedRules()).hasSize(5);
        assertThat(score.score())
                .as("the raw weights sum past 1.0")
                .isEqualByComparingTo("1.000");
    }

    /**
     * The weights are chosen so a decline always needs at least two independent
     * signals. If this ever fails, one rule alone can auto-decline a payment.
     */
    @Test
    void noSingleRuleCanReachTheDeclineThreshold() {
        for (RiskRule rule : RiskRule.values()) {
            assertThat(properties.weightOf(rule))
                    .as("weight of %s", rule)
                    .isLessThan(properties.getHighThreshold());
        }
    }

    // --- banding ------------------------------------------------------------

    @Test
    void aScoreAtTheLowThresholdIsAlreadyAmbiguous() {
        properties.setLowThreshold(new BigDecimal("0.300"));

        RiskScore score = scorer.score(unremarkable().ordersInWindow(3).build());

        assertThat(score.score()).isEqualByComparingTo("0.300");
        assertThat(score.band()).isEqualTo(RiskBand.MEDIUM);
        assertThat(score.decision()).isEqualTo(RiskDecision.MANUAL_REVIEW);
    }

    @Test
    void aScoreJustUnderTheLowThresholdIsApproved() {
        properties.setLowThreshold(new BigDecimal("0.301"));

        RiskScore score = scorer.score(unremarkable().ordersInWindow(3).build());

        assertThat(score.band()).isEqualTo(RiskBand.LOW);
        assertThat(score.decision()).isEqualTo(RiskDecision.AUTO_APPROVE);
    }

    @Test
    void aScoreAtTheHighThresholdIsDeclined() {
        RiskScore score = scorer.score(unremarkable()
                .consecutiveDeclines(2)
                .ordersInWindow(3)
                .build());

        assertThat(score.score())
                .as("0.400 declines + 0.300 velocity lands exactly on 0.700")
                .isEqualByComparingTo("0.700");
        assertThat(score.band()).isEqualTo(RiskBand.HIGH);
        assertThat(score.decision()).isEqualTo(RiskDecision.AUTO_DECLINE);
    }

    @Test
    void onlyTheMiddleBandIsWorthAskingTheModelAbout() {
        assertThat(scorer.score(unremarkable().build())
                .warrantsLlmAdvice())
                .as("LOW")
                .isFalse();

        assertThat(scorer.score(unremarkable().consecutiveDeclines(2).build())
                .warrantsLlmAdvice())
                .as("MEDIUM")
                .isTrue();

        assertThat(scorer.score(unremarkable()
                .consecutiveDeclines(2)
                .ordersInWindow(3)
                .build()).warrantsLlmAdvice())
                .as("HIGH")
                .isFalse();
    }

    // --- evidence -----------------------------------------------------------

    @Test
    void aFiredRuleCarriesItsWeightAndTheEvidenceForIt() {
        FiredRule fired = scorer.score(
                unremarkable().countries("TR", "DE").build()
        ).firedRules().getFirst();

        assertThat(fired.weight()).isEqualByComparingTo("0.250");
        assertThat(fired.detail()).contains("TR", "DE");
    }
}
