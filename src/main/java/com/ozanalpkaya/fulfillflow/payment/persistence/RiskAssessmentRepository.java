package com.ozanalpkaya.fulfillflow.payment.persistence;

import com.ozanalpkaya.fulfillflow.payment.domain.RiskAssessment;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RiskAssessmentRepository
        extends JpaRepository<RiskAssessment, UUID> {

    @EntityGraph(attributePaths = "firedRules")
    Optional<RiskAssessment> findByPaymentId(UUID paymentId);
}
