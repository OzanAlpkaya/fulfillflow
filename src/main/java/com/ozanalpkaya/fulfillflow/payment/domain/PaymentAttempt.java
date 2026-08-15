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

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * One round trip to the payment provider.
 *
 * <p>The customer and the instrument are <strong>copied from the parent
 * payment</strong> rather than read through it. The "consecutive failed
 * attempts with the same payment method" risk rule looks up attempts by
 * instrument across every payment a customer has made, and denormalising keeps
 * that a single indexed read instead of a join back through {@code payments}.
 */
@Entity
@Table(name = "payment_attempts")
public class PaymentAttempt {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "method_token", nullable = false, length = 100)
    private String methodToken;

    @Column(name = "attempt_no", nullable = false)
    private int attemptNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentAttemptOutcome outcome;

    @Column(name = "provider_reference", length = 100)
    private String providerReference;

    @Column(name = "provider_code", length = 50)
    private String providerCode;

    @Column(length = 255)
    private String message;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected PaymentAttempt() {
    }

    public PaymentAttempt(
            UUID id,
            Payment payment,
            UUID customerId,
            String methodToken,
            int attemptNo,
            PaymentAttemptOutcome outcome,
            String providerReference,
            String providerCode,
            String message,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.payment = payment;
        this.customerId = customerId;
        this.methodToken = methodToken;
        this.attemptNo = attemptNo;
        this.outcome = outcome;
        this.providerReference = providerReference;
        this.providerCode = providerCode;
        this.message = message;
        this.createdAt = createdAt;
    }

    static PaymentAttempt create(
            Payment payment,
            int attemptNo,
            PaymentAttemptOutcome outcome,
            String providerReference,
            String providerCode,
            String message
    ) {
        return new PaymentAttempt(
                UUID.randomUUID(),
                payment,
                payment.getCustomerId(),
                payment.getMethodToken(),
                attemptNo,
                outcome,
                providerReference,
                providerCode,
                message,
                OffsetDateTime.now()
        );
    }

    public UUID getId() {
        return id;
    }

    public Payment getPayment() {
        return payment;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getMethodToken() {
        return methodToken;
    }

    public int getAttemptNo() {
        return attemptNo;
    }

    public PaymentAttemptOutcome getOutcome() {
        return outcome;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getProviderCode() {
        return providerCode;
    }

    public String getMessage() {
        return message;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
