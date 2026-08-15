package com.ozanalpkaya.fulfillflow.payment.application;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;

import java.util.UUID;

/**
 * @param methodToken the instrument, as the provider would tokenise it — never
 *                    a raw card number
 */
public record InitiatePaymentCommand(
        UUID orderId,
        PaymentMethod method,
        String methodToken
) {
}
