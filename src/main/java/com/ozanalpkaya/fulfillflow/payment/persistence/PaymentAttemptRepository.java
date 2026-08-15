package com.ozanalpkaya.fulfillflow.payment.persistence;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttempt;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentAttemptRepository
        extends JpaRepository<PaymentAttempt, UUID> {

    /**
     * The most recent attempts on one instrument, newest first.
     *
     * <p>Bounded deliberately: the risk rule only cares how many declines are at
     * the <em>front</em> of this list, so there is no reason to read a
     * customer's entire payment history to answer it.
     */
    List<PaymentAttempt> findTop10ByCustomerIdAndMethodTokenOrderByCreatedAtDesc(
            UUID customerId,
            String methodToken
    );
}
