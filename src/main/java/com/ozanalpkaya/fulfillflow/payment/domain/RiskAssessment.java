package com.ozanalpkaya.fulfillflow.payment.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Why a payment was approved, held or declined.
 *
 * <p>Written for <strong>every</strong> payment, including the ones the LLM never
 * saw. {@code score}, {@code band}, {@code decision} and the fired rules all come
 * from the deterministic layer, which is what lets the heuristic be exercised on
 * its own with no API key.
 *
 * <p>The {@code llm*} fields are advisory and stay null unless the score landed
 * in the review band <em>and</em> a client was enabled. Nothing in the payment
 * flow branches on {@link #llmRecommendation} — a held payment is released by a
 * reviewer, never by the model.
 */
@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {

    @Id
    private UUID id;

    @Column(name = "payment_id", nullable = false, unique = true)
    private UUID paymentId;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal score;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RiskBand band;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RiskDecision decision;

    @OneToMany(
            mappedBy = "assessment",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<RiskAssessmentRule> firedRules = new ArrayList<>();

    @Column(name = "llm_invoked", nullable = false)
    private boolean llmInvoked;

    @Enumerated(EnumType.STRING)
    @Column(name = "llm_recommendation", length = 10)
    private RiskRecommendation llmRecommendation;

    @Column(name = "llm_explanation", columnDefinition = "TEXT")
    private String llmExplanation;

    @Column(name = "llm_model", length = 100)
    private String llmModel;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected RiskAssessment() {
    }

    public RiskAssessment(
            UUID id,
            UUID paymentId,
            BigDecimal score,
            RiskBand band,
            RiskDecision decision,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.paymentId = paymentId;
        this.score = score;
        this.band = band;
        this.decision = decision;
        this.createdAt = createdAt;
    }

    public static RiskAssessment create(
            UUID paymentId,
            BigDecimal score,
            RiskBand band
    ) {
        return new RiskAssessment(
                UUID.randomUUID(),
                paymentId,
                score,
                band,
                band.decision(),
                OffsetDateTime.now()
        );
    }

    public RiskAssessmentRule addFiredRule(
            RiskRule rule,
            BigDecimal weight,
            String detail
    ) {
        RiskAssessmentRule fired =
                RiskAssessmentRule.create(this, rule, weight, detail);

        this.firedRules.add(fired);

        return fired;
    }

    /**
     * Attaches what the model said. Deliberately does not touch
     * {@link #decision} — the recommendation is recorded for the reviewer, not
     * acted on.
     */
    public void recordLlmAdvice(
            String model,
            RiskRecommendation recommendation,
            String explanation
    ) {
        this.llmInvoked = true;
        this.llmModel = model;
        this.llmRecommendation = recommendation;
        this.llmExplanation = explanation;
    }

    /**
     * Marks that the model was asked but could not answer — a timeout, an
     * oversized prompt, or a provider error. The assessment stands on its
     * heuristic result alone.
     */
    public void recordLlmFailure(String model, String reason) {
        this.llmInvoked = true;
        this.llmModel = model;
        this.llmExplanation = "No recommendation available: " + reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public BigDecimal getScore() {
        return score;
    }

    public RiskBand getBand() {
        return band;
    }

    public RiskDecision getDecision() {
        return decision;
    }

    public List<RiskAssessmentRule> getFiredRules() {
        return Collections.unmodifiableList(firedRules);
    }

    public boolean isLlmInvoked() {
        return llmInvoked;
    }

    public RiskRecommendation getLlmRecommendation() {
        return llmRecommendation;
    }

    public String getLlmExplanation() {
        return llmExplanation;
    }

    public String getLlmModel() {
        return llmModel;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
