package com.ozanalpkaya.fulfillflow.payment.application;

import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotFoundException;
import com.ozanalpkaya.fulfillflow.payment.persistence.PaymentRepository;
import com.ozanalpkaya.fulfillflow.payment.provider.AuthorizationResult;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Commits a change to a payment's state, each call in its own transaction.
 *
 * <p>Its own bean for the same two reasons {@code OrderStateWriter} is:
 * {@link PaymentService} has to sequence database writes around calls to an
 * external provider, and a {@code @Transactional} method invoked on {@code this}
 * bypasses Spring's proxy and silently runs with no transaction at all.
 *
 * <p>Every method here is short and touches only the database — the provider
 * call always happens between them, never inside one.
 */
@Component
public class PaymentStateWriter {

    private static final String PAYMENT_REFERENCE_PREFIX = "PAY-";

    private final PaymentRepository paymentRepository;

    public PaymentStateWriter(PaymentRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public Payment createPending(
            UUID orderId,
            UUID customerId,
            PaymentMethod method,
            String methodToken,
            BigDecimal amount,
            String currency
    ) {
        return paymentRepository.save(Payment.create(
                nextReference(),
                orderId,
                customerId,
                method,
                methodToken,
                amount,
                currency
        ));
    }

    @Transactional
    public Payment hold(UUID paymentId) {
        Payment payment = load(paymentId);

        payment.holdForReview();

        return payment;
    }

    @Transactional
    public Payment authorize(UUID paymentId, AuthorizationResult result) {
        Payment payment = load(paymentId);

        recordAttempt(payment, result);
        payment.authorize();

        return payment;
    }

    @Transactional
    public Payment capture(UUID paymentId, AuthorizationResult result) {
        Payment payment = load(paymentId);

        recordAttempt(payment, result);
        payment.capture();

        return payment;
    }

    /**
     * @param result what the provider said, or null when nothing was ever sent
     *               to it — a reviewer's rejection is not a provider attempt
     */
    @Transactional
    public Payment fail(UUID paymentId, String reason, AuthorizationResult result) {
        Payment payment = load(paymentId);

        if (result != null) {
            recordAttempt(payment, result);
        }

        payment.fail(reason);

        return payment;
    }

    private void recordAttempt(Payment payment, AuthorizationResult result) {
        payment.recordAttempt(
                result.outcome(),
                result.providerReference(),
                result.providerCode(),
                result.message()
        );
    }

    private Payment load(UUID paymentId) {
        return paymentRepository.findWithAttemptsById(paymentId)
                .orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    private String nextReference() {
        return PAYMENT_REFERENCE_PREFIX
                + "%08d".formatted(paymentRepository.nextPaymentNumber());
    }
}
