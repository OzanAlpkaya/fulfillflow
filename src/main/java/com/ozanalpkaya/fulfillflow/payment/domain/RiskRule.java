package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * The deterministic rules the heuristic layer evaluates, one per ROADMAP's risk
 * assessment list.
 *
 * <p>The weight a rule contributes is not on the enum — it is configuration, so
 * it can be tuned without a code change. What is fixed here is the rule's
 * identity and how it reads to a human, since both end up in the stored
 * assessment and in the prompt the LLM sees.
 */
public enum RiskRule {

    HIGH_ORDER_AMOUNT(
            "Order total is above the review threshold"
    ),
    CUSTOMER_ORDER_VELOCITY(
            "Customer placed an unusual number of orders in a short window"
    ),
    BILLING_SHIPPING_COUNTRY_MISMATCH(
            "Billing country differs from shipping country"
    ),
    CONSECUTIVE_FAILED_ATTEMPTS(
            "Recent payments with this instrument were declined in a row"
    ),
    NEW_CUSTOMER_HIGH_AMOUNT(
            "A newly registered customer is placing a high-value order"
    );

    private final String description;

    RiskRule(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}
