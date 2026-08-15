package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.domain.ReviewDecision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * @param reviewer who decided. A free-text field until Sprint 15 introduces
 *                 authentication and the support-agent role that will supply it.
 */
public record ReviewPaymentRequest(

        @NotNull
        ReviewDecision decision,

        @Size(max = 100)
        String reviewer

) {

    public String reviewerOrAnonymous() {
        return reviewer == null || reviewer.isBlank() ? "unknown" : reviewer;
    }
}
