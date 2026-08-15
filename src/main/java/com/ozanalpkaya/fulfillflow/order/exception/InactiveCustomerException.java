package com.ozanalpkaya.fulfillflow.order.exception;

import java.util.UUID;

public class InactiveCustomerException extends RuntimeException {

    public InactiveCustomerException(UUID customerId) {
        super("Customer is not active and cannot place an order: " + customerId);
    }
}
