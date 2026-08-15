package com.ozanalpkaya.fulfillflow.payment.persistence;

import com.ozanalpkaya.fulfillflow.payment.domain.Payment;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByReference(String reference);

    /**
     * Loads the payment with its attempt history, so the detail response does
     * not trigger a query per attempt.
     */
    @EntityGraph(attributePaths = "attempts")
    Optional<Payment> findWithAttemptsById(UUID paymentId);

    List<Payment> findAllByOrderIdOrderByCreatedAtDesc(UUID orderId);

    /**
     * The service-level half of "an order can't be paid twice" — the partial
     * unique index is what actually holds under concurrency, this is what gives
     * a caller a sensible error instead of a constraint violation.
     */
    Optional<Payment> findFirstByOrderIdAndStatusIn(
            UUID orderId,
            Collection<PaymentStatus> statuses
    );

    @NativeQuery("SELECT nextval('payment_reference_seq')")
    long nextPaymentNumber();
}
