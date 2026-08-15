package com.ozanalpkaya.fulfillflow.payment.domain;

import com.ozanalpkaya.fulfillflow.payment.exception.InvalidPaymentStatusTransitionException;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * One attempt to collect the money for an order.
 *
 * <p>{@link PaymentAttempt} is part of this aggregate: every call to the
 * provider is recorded here, successful or not, so a payment carries its own
 * history rather than only its current state.
 *
 * <p>The order and the customer are referenced by id rather than by a JPA
 * association — the payment module must not import their entities.
 *
 * <p>The amount is copied from the order at creation and never recomputed. The
 * order total is server-side (Sprint 3) and cannot change once the order leaves
 * {@code CREATED}, so this is a snapshot of a value that is already settled.
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(nullable = false, unique = true, length = 50)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod method;

    @Column(name = "method_token", nullable = false, length = 100)
    private String methodToken;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @OneToMany(
            mappedBy = "payment",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("attemptNo ASC")
    private List<PaymentAttempt> attempts = new ArrayList<>();

    @Column(name = "authorized_at")
    private OffsetDateTime authorizedAt;

    @Column(name = "captured_at")
    private OffsetDateTime capturedAt;

    @Column(name = "failed_at")
    private OffsetDateTime failedAt;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Payment() {
    }

    public Payment(
            UUID id,
            UUID orderId,
            UUID customerId,
            String reference,
            PaymentStatus status,
            PaymentMethod method,
            String methodToken,
            BigDecimal amount,
            String currency,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.orderId = orderId;
        this.customerId = customerId;
        this.reference = reference;
        this.status = status;
        this.method = method;
        this.methodToken = methodToken;
        this.amount = amount;
        this.currency = currency;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Payment create(
            String reference,
            UUID orderId,
            UUID customerId,
            PaymentMethod method,
            String methodToken,
            BigDecimal amount,
            String currency
    ) {
        OffsetDateTime now = OffsetDateTime.now();

        return new Payment(
                UUID.randomUUID(),
                orderId,
                customerId,
                reference,
                PaymentStatus.PENDING,
                method,
                methodToken,
                amount,
                currency,
                now,
                now
        );
    }

    /**
     * Records what the provider said. Kept separate from the status changes
     * below because an attempt is evidence, not a decision: a declined attempt
     * is recorded whether or not the payment is then failed or retried.
     */
    public PaymentAttempt recordAttempt(
            PaymentAttemptOutcome outcome,
            String providerReference,
            String providerCode,
            String message
    ) {
        PaymentAttempt attempt = PaymentAttempt.create(
                this,
                this.attempts.size() + 1,
                outcome,
                providerReference,
                providerCode,
                message
        );

        this.attempts.add(attempt);
        this.updatedAt = OffsetDateTime.now();

        return attempt;
    }

    /**
     * Parks the payment for a human decision. The only way out is
     * {@link #authorize()} or {@link #fail(String)}, and only a reviewer calls
     * either — this is what keeps an LLM recommendation from being applied on
     * its own.
     */
    public void holdForReview() {
        transitionTo(PaymentStatus.PENDING_REVIEW);
    }

    public void authorize() {
        transitionTo(PaymentStatus.AUTHORIZED);

        this.authorizedAt = OffsetDateTime.now();
    }

    public void capture() {
        transitionTo(PaymentStatus.CAPTURED);

        this.capturedAt = OffsetDateTime.now();
    }

    public void fail(String reason) {
        transitionTo(PaymentStatus.FAILED);

        this.failedAt = OffsetDateTime.now();
        this.failureReason = reason;
    }

    public void cancel(String reason) {
        transitionTo(PaymentStatus.CANCELLED);

        this.failureReason = reason;
    }

    private void transitionTo(PaymentStatus target) {
        if (!this.status.canTransitionTo(target)) {
            throw new InvalidPaymentStatusTransitionException(
                    this.id,
                    this.status,
                    target
            );
        }

        this.status = target;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public String getReference() {
        return reference;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getMethodToken() {
        return methodToken;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public List<PaymentAttempt> getAttempts() {
        return Collections.unmodifiableList(attempts);
    }

    public OffsetDateTime getAuthorizedAt() {
        return authorizedAt;
    }

    public OffsetDateTime getCapturedAt() {
        return capturedAt;
    }

    public OffsetDateTime getFailedAt() {
        return failedAt;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public long getVersion() {
        return version;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
