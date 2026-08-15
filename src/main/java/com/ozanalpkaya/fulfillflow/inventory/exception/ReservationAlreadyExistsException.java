package com.ozanalpkaya.fulfillflow.inventory.exception;

import java.util.UUID;

public class ReservationAlreadyExistsException extends RuntimeException {

    public ReservationAlreadyExistsException(UUID orderId) {
        super("Order already holds an active inventory reservation: " + orderId);
    }
}
