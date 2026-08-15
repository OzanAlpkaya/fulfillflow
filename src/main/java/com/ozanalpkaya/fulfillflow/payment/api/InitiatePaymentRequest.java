package com.ozanalpkaya.fulfillflow.payment.api;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * No amount is accepted from the client. The order total is computed
 * server-side (Sprint 3) and the payment is for exactly that — letting a caller
 * name the amount would undo the rule.
 */
public record InitiatePaymentRequest(

        @NotNull
        UUID orderId,

        @NotNull
        PaymentMethod method,

        @NotBlank
        @Size(max = 100)
        String methodToken

) {
}
