package com.ozanalpkaya.fulfillflow.payment.provider;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What a provider needs to authorize a payment.
 *
 * <p>Deliberately not the {@link com.ozanalpkaya.fulfillflow.payment.domain.Payment}
 * entity: a provider is an outside system and must not be handed a JPA entity
 * whose state it could mutate.
 */
public record AuthorizationRequest(
        String paymentReference,
        UUID orderId,
        PaymentMethod method,
        String methodToken,
        BigDecimal amount,
        String currency
) {
}
