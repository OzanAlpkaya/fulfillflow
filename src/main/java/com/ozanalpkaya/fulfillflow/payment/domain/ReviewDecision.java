package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * What a reviewer decided about a payment the heuristic held back.
 *
 * <p>Sprint 15 introduces the support-agent role that is allowed to make this
 * call; until then the review endpoint is open.
 */
public enum ReviewDecision {

    APPROVE,
    REJECT
}
