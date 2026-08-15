package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskRule;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * Everything the heuristic layer can be tuned with.
 *
 * <p>Weights and thresholds are configuration rather than constants so the
 * scoring can be retuned without touching the rules. What a rule <em>means</em>
 * is code; what it is worth is a number.
 */
@Component
@ConfigurationProperties(prefix = "fulfillflow.risk")
public class RiskProperties {

    /** At or above this score a payment is held for review. */
    private BigDecimal lowThreshold = new BigDecimal("0.400");

    /** At or above this score a payment is declined outright. */
    private BigDecimal highThreshold = new BigDecimal("0.700");

    /** Order totals at or above this fire {@code HIGH_ORDER_AMOUNT}. */
    private BigDecimal highAmountThreshold = new BigDecimal("5000.00");

    /** How far back the velocity check looks. */
    private Duration velocityWindow = Duration.ofHours(1);

    /** Orders within the window, at or above which the velocity rule fires. */
    private int velocityThreshold = 3;

    /** Consecutive declines on one instrument before that rule fires. */
    private int consecutiveDeclineThreshold = 2;

    /** An account younger than this counts as new. */
    private Duration newCustomerAge = Duration.ofDays(7);

    /** The amount a new customer's order has to reach to be suspicious. */
    private BigDecimal newCustomerAmountThreshold = new BigDecimal("1000.00");

    private final Weights weights = new Weights();

    /**
     * What each rule contributes to the score. The defaults are set so that no
     * single rule can reach {@link #highThreshold} alone — a decline always
     * takes at least two independent signals — while the two strongest together
     * clear it.
     */
    public static class Weights {

        private BigDecimal highOrderAmount = new BigDecimal("0.250");
        private BigDecimal customerOrderVelocity = new BigDecimal("0.300");
        private BigDecimal billingShippingCountryMismatch =
                new BigDecimal("0.250");
        private BigDecimal consecutiveFailedAttempts = new BigDecimal("0.400");
        private BigDecimal newCustomerHighAmount = new BigDecimal("0.300");

        public BigDecimal getHighOrderAmount() {
            return highOrderAmount;
        }

        public void setHighOrderAmount(BigDecimal highOrderAmount) {
            this.highOrderAmount = highOrderAmount;
        }

        public BigDecimal getCustomerOrderVelocity() {
            return customerOrderVelocity;
        }

        public void setCustomerOrderVelocity(BigDecimal customerOrderVelocity) {
            this.customerOrderVelocity = customerOrderVelocity;
        }

        public BigDecimal getBillingShippingCountryMismatch() {
            return billingShippingCountryMismatch;
        }

        public void setBillingShippingCountryMismatch(
                BigDecimal billingShippingCountryMismatch
        ) {
            this.billingShippingCountryMismatch =
                    billingShippingCountryMismatch;
        }

        public BigDecimal getConsecutiveFailedAttempts() {
            return consecutiveFailedAttempts;
        }

        public void setConsecutiveFailedAttempts(
                BigDecimal consecutiveFailedAttempts
        ) {
            this.consecutiveFailedAttempts = consecutiveFailedAttempts;
        }

        public BigDecimal getNewCustomerHighAmount() {
            return newCustomerHighAmount;
        }

        public void setNewCustomerHighAmount(BigDecimal newCustomerHighAmount) {
            this.newCustomerHighAmount = newCustomerHighAmount;
        }
    }

    public BigDecimal weightOf(RiskRule rule) {
        return switch (rule) {
            case HIGH_ORDER_AMOUNT -> weights.getHighOrderAmount();
            case CUSTOMER_ORDER_VELOCITY -> weights.getCustomerOrderVelocity();
            case BILLING_SHIPPING_COUNTRY_MISMATCH ->
                    weights.getBillingShippingCountryMismatch();
            case CONSECUTIVE_FAILED_ATTEMPTS ->
                    weights.getConsecutiveFailedAttempts();
            case NEW_CUSTOMER_HIGH_AMOUNT -> weights.getNewCustomerHighAmount();
        };
    }

    public BigDecimal getLowThreshold() {
        return lowThreshold;
    }

    public void setLowThreshold(BigDecimal lowThreshold) {
        this.lowThreshold = lowThreshold;
    }

    public BigDecimal getHighThreshold() {
        return highThreshold;
    }

    public void setHighThreshold(BigDecimal highThreshold) {
        this.highThreshold = highThreshold;
    }

    public BigDecimal getHighAmountThreshold() {
        return highAmountThreshold;
    }

    public void setHighAmountThreshold(BigDecimal highAmountThreshold) {
        this.highAmountThreshold = highAmountThreshold;
    }

    public Duration getVelocityWindow() {
        return velocityWindow;
    }

    public void setVelocityWindow(Duration velocityWindow) {
        this.velocityWindow = velocityWindow;
    }

    public int getVelocityThreshold() {
        return velocityThreshold;
    }

    public void setVelocityThreshold(int velocityThreshold) {
        this.velocityThreshold = velocityThreshold;
    }

    public int getConsecutiveDeclineThreshold() {
        return consecutiveDeclineThreshold;
    }

    public void setConsecutiveDeclineThreshold(int consecutiveDeclineThreshold) {
        this.consecutiveDeclineThreshold = consecutiveDeclineThreshold;
    }

    public Duration getNewCustomerAge() {
        return newCustomerAge;
    }

    public void setNewCustomerAge(Duration newCustomerAge) {
        this.newCustomerAge = newCustomerAge;
    }

    public BigDecimal getNewCustomerAmountThreshold() {
        return newCustomerAmountThreshold;
    }

    public void setNewCustomerAmountThreshold(
            BigDecimal newCustomerAmountThreshold
    ) {
        this.newCustomerAmountThreshold = newCustomerAmountThreshold;
    }

    public Weights getWeights() {
        return weights;
    }
}
