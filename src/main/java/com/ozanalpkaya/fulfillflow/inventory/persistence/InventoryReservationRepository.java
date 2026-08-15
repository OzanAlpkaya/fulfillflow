package com.ozanalpkaya.fulfillflow.inventory.persistence;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryReservation;
import com.ozanalpkaya.fulfillflow.inventory.domain.ReservationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryReservationRepository
        extends JpaRepository<InventoryReservation, UUID> {

    @EntityGraph(attributePaths = "items")
    Optional<InventoryReservation> findByOrderIdAndStatus(
            UUID orderId,
            ReservationStatus status
    );

    @EntityGraph(attributePaths = "items")
    Optional<InventoryReservation> findWithItemsById(UUID reservationId);

    List<InventoryReservation> findAllByOrderIdOrderByCreatedAtDesc(
            UUID orderId
    );

    boolean existsByOrderIdAndStatus(UUID orderId, ReservationStatus status);

    /**
     * Reservations whose hold has lapsed but which still show as ACTIVE. Sprint
     * 17 sweeps these; Sprint 4 only records enough for it to find them.
     */
    List<InventoryReservation> findAllByStatusAndExpiresAtBefore(
            ReservationStatus status,
            OffsetDateTime instant
    );
}
