package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskRule;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The deterministic risk layer.
 *
 * <p>This is the whole assessment as far as the payment flow is concerned. It
 * runs first, always, and produces a score, a band and a decision on its own —
 * the LLM is an optional commentary on the ambiguous middle, never a step this
 * depends on.
 *
 * <p>No I/O, no clock, no Spring beyond the properties: everything it scores is
 * handed to it in a {@link RiskContext}, so every rule is unit-testable with
 * plain values.
 */
@Component
public class RiskScorer {

    private static final BigDecimal MAX_SCORE = BigDecimal.ONE;
    private static final int SCORE_SCALE = 3;

    private final RiskProperties properties;

    public RiskScorer(RiskProperties properties) {
        this.properties = properties;
    }

    public RiskScore score(RiskContext context) {
        List<FiredRule> fired = new ArrayList<>();

        highOrderAmount(context).ifPresent(fired::add);
        customerOrderVelocity(context).ifPresent(fired::add);
        countryMismatch(context).ifPresent(fired::add);
        consecutiveFailedAttempts(context).ifPresent(fired::add);
        newCustomerHighAmount(context).ifPresent(fired::add);

        BigDecimal total = fired.stream()
                .map(FiredRule::weight)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .min(MAX_SCORE)
                .setScale(SCORE_SCALE, RoundingMode.HALF_UP);

        return new RiskScore(total, bandFor(total), List.copyOf(fired));
    }

    /**
     * ROADMAP's banding, read literally: low is strictly below the low
     * threshold, high is at or above the high threshold, and everything between
     * is the ambiguous band.
     */
    private RiskBand bandFor(BigDecimal score) {
        if (score.compareTo(properties.getHighThreshold()) >= 0) {
            return RiskBand.HIGH;
        }

        if (score.compareTo(properties.getLowThreshold()) >= 0) {
            return RiskBand.MEDIUM;
        }

        return RiskBand.LOW;
    }

    private Optional<FiredRule> highOrderAmount(RiskContext context) {
        BigDecimal threshold = properties.getHighAmountThreshold();

        if (context.orderAmount().compareTo(threshold) < 0) {
            return Optional.empty();
        }

        return fire(
                RiskRule.HIGH_ORDER_AMOUNT,
                "Order total %s is at or above the %s review threshold"
                        .formatted(context.orderAmount(), threshold)
        );
    }

    private Optional<FiredRule> customerOrderVelocity(
            RiskContext context
    ) {
        int threshold = properties.getVelocityThreshold();

        if (context.ordersInWindow() < threshold) {
            return Optional.empty();
        }

        return fire(
                RiskRule.CUSTOMER_ORDER_VELOCITY,
                "%d orders in the last %s, threshold is %d".formatted(
                        context.ordersInWindow(),
                        properties.getVelocityWindow(),
                        threshold
                )
        );
    }

    /**
     * Only fires when both countries are actually known. Sprint 3's orders have
     * no addresses at all, and a missing address is not evidence of fraud.
     */
    private Optional<FiredRule> countryMismatch(RiskContext context) {
        String billing = context.billingCountry();
        String shipping = context.shippingCountry();

        if (billing == null || shipping == null || billing.equals(shipping)) {
            return Optional.empty();
        }

        return fire(
                RiskRule.BILLING_SHIPPING_COUNTRY_MISMATCH,
                "Billing country %s does not match shipping country %s"
                        .formatted(billing, shipping)
        );
    }

    private Optional<FiredRule> consecutiveFailedAttempts(
            RiskContext context
    ) {
        int threshold = properties.getConsecutiveDeclineThreshold();

        if (context.consecutiveDeclines() < threshold) {
            return Optional.empty();
        }

        return fire(
                RiskRule.CONSECUTIVE_FAILED_ATTEMPTS,
                "%d consecutive declines on this payment method, threshold is %d"
                        .formatted(context.consecutiveDeclines(), threshold)
        );
    }

    private Optional<FiredRule> newCustomerHighAmount(
            RiskContext context
    ) {
        boolean newCustomer = context.customerAge()
                .compareTo(properties.getNewCustomerAge()) < 0;

        boolean highAmount = context.orderAmount()
                .compareTo(properties.getNewCustomerAmountThreshold()) >= 0;

        if (!newCustomer || !highAmount) {
            return Optional.empty();
        }

        return fire(
                RiskRule.NEW_CUSTOMER_HIGH_AMOUNT,
                "Account is %s old and the order total is %s".formatted(
                        context.customerAge(),
                        context.orderAmount()
                )
        );
    }

    private Optional<FiredRule> fire(RiskRule rule, String detail) {
        return Optional.of(
                new FiredRule(rule, properties.weightOf(rule), detail)
        );
    }
}
