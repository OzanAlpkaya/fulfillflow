package com.ozanalpkaya.fulfillflow.payment.domain;

/**
 * How the customer is paying. The instrument itself is the method token on
 * {@link Payment} — this is only its kind.
 */
public enum PaymentMethod {

    CARD,
    BANK_TRANSFER,
    WALLET
}
