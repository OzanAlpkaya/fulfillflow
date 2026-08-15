package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

public class ReservationNotFoundException extends RuntimeException {

    public ReservationNotFoundException(UUID orderId) {
        super("No active inventory reservation for order: " + orderId);
    }
}
