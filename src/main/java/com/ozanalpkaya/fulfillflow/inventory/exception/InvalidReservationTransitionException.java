package com.ozanalpkaya.fulfillflow.inventory.exception;

import com.ozanalpkaya.fulfillflow.inventory.domain.ReservationStatus;

import java.util.UUID;

public class InvalidReservationTransitionException extends RuntimeException {

    private final ReservationStatus currentStatus;
    private final ReservationStatus targetStatus;

    public InvalidReservationTransitionException(
            UUID reservationId,
            ReservationStatus currentStatus,
            ReservationStatus targetStatus
    ) {
        super("Reservation %s cannot move from %s to %s (allowed: %s)".formatted(
                reservationId,
                currentStatus,
                targetStatus,
                currentStatus.allowedNextStates().isEmpty()
                        ? "none, it no longer holds stock"
                        : currentStatus.allowedNextStates()
        ));

        this.currentStatus = currentStatus;
        this.targetStatus = targetStatus;
    }

    public ReservationStatus getCurrentStatus() {
        return currentStatus;
    }

    public ReservationStatus getTargetStatus() {
        return targetStatus;
    }
}
