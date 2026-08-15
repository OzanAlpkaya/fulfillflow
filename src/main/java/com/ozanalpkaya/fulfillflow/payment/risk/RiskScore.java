package com.ozanalpkaya.fulfillflow.payment.risk;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskBand;
import com.ozanalpkaya.fulfillflow.payment.domain.RiskDecision;

import java.math.BigDecimal;
import java.util.List;

/**
 * The heuristic layer's verdict: a score, the band it falls in, and the rules
 * that got it there.
 *
 * <p>This is a complete, usable result on its own — the LLM never produces one
 * and never changes one.
 */
public record RiskScore(
        BigDecimal score,
        RiskBand band,
        List<FiredRule> firedRules
) {

    public RiskDecision decision() {
        return band.decision();
    }

    /** Whether this score is ambiguous enough to be worth asking the LLM. */
    public boolean warrantsLlmAdvice() {
        return band.warrantsLlmAdvice();
    }
}
