package com.ozanalpkaya.fulfillflow.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One rule that fired, and what it contributed to the score.
 *
 * <p>The weight is stored rather than looked up from configuration when read
 * back: retuning a weight later must not rewrite the reason an old payment was
 * held.
 */
@Entity
@Table(name = "risk_assessment_rules")
public class RiskAssessmentRule {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "risk_assessment_id", nullable = false)
    private RiskAssessment assessment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private RiskRule rule;

    @Column(nullable = false, precision = 4, scale = 3)
    private BigDecimal weight;

    @Column(length = 255)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected RiskAssessmentRule() {
    }

    public RiskAssessmentRule(
            UUID id,
            RiskAssessment assessment,
            RiskRule rule,
            BigDecimal weight,
            String detail,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.assessment = assessment;
        this.rule = rule;
        this.weight = weight;
        this.detail = detail;
        this.createdAt = createdAt;
    }

    static RiskAssessmentRule create(
            RiskAssessment assessment,
            RiskRule rule,
            BigDecimal weight,
            String detail
    ) {
        return new RiskAssessmentRule(
                UUID.randomUUID(),
                assessment,
                rule,
                weight,
                detail,
                OffsetDateTime.now()
        );
    }

    public UUID getId() {
        return id;
    }

    public RiskAssessment getAssessment() {
        return assessment;
    }

    public RiskRule getRule() {
        return rule;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    public String getDetail() {
        return detail;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
