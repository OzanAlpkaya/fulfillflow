package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskRule;

import java.math.BigDecimal;

/**
 * A rule that matched, what it was worth, and why it matched.
 *
 * <p>{@code detail} is the human-readable evidence — it is stored on the
 * assessment and is what a reviewer (and the LLM prompt) actually reads.
 */
public record FiredRule(
        RiskRule rule,
        BigDecimal weight,
        String detail
) {
}
