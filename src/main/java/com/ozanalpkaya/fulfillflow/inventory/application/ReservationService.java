package com.ozanalpkaya.fulfillflow.inventory.application;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryReservation;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryReservationItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.ReservationStatus;
import com.ozanalpkaya.fulfillflow.inventory.exception.NoInventoryForVariantException;
import com.ozanalpkaya.fulfillflow.inventory.exception.ReservationAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.inventory.exception.ReservationNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryReservationRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Holds stock for an order, all lines or none.
 *
 * <h2>Why pessimistic locking here, when Sprint 2 chose optimistic</h2>
 *
 * <p>A Sprint 2 stock edit touches a single row, so losing a version race costs
 * one cheap retry — {@code InventoryService} does exactly that.
 *
 * <p>A reservation touches every line of an order in one transaction and must be
 * all-or-nothing. Under optimistic locking a conflict on any one row rolls back
 * the whole transaction, so the retry redoes work already done, and two orders
 * competing for the same popular variant can livelock retrying each other.
 * Taking {@code PESSIMISTIC_WRITE} up front makes contenders queue on precisely
 * the rows they need, which is what turns "two orders, one unit" from a race
 * into a deterministic outcome.
 *
 * <p>The lock is always acquired through a repository method that orders rows by
 * id, so concurrent reservations cannot deadlock by grabbing the same rows in
 * different orders.
 */
@Service
public class ReservationService {

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryReservationRepository reservationRepository;
    private final Duration reservationTtl;

    public ReservationService(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryReservationRepository reservationRepository,
            @Value("${fulfillflow.reservation.ttl:PT30M}") Duration reservationTtl
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.reservationRepository = reservationRepository;
        this.reservationTtl = reservationTtl;
    }

    /**
     * Reserves every line or nothing at all.
     *
     * <p>Availability is checked for all lines <em>before</em> any stock moves,
     * so a later line failing cannot leave earlier ones half-held. The
     * transaction would roll them back anyway; deciding first also means the
     * failure names the line that actually could not be met.
     */
    @Transactional
    public InventoryReservation reserve(ReserveStockCommand command) {
        if (reservationRepository.existsByOrderIdAndStatus(
                command.orderId(),
                ReservationStatus.ACTIVE
        )) {
            throw new ReservationAlreadyExistsException(command.orderId());
        }

        List<ReserveStockLine> lines = mergeLinesByVariant(command.lines());

        // One locking query for every variant on the order, ordered by id.
        List<InventoryItem> lockedItems =
                inventoryItemRepository.lockAllByProductVariantIds(
                        lines.stream()
                                .map(ReserveStockLine::productVariantId)
                                .collect(Collectors.toSet())
                );

        Map<UUID, List<InventoryItem>> itemsByVariant = lockedItems.stream()
                .collect(Collectors.groupingBy(
                        InventoryItem::getProductVariantId
                ));

        // Decide everything first — no stock moves in this loop.
        Map<InventoryItem, Integer> plan = new LinkedHashMap<>();

        for (ReserveStockLine line : lines) {
            plan.put(
                    chooseWarehouseFor(line, itemsByVariant),
                    line.quantity()
            );
        }

        OffsetDateTime expiresAt = OffsetDateTime.now().plus(reservationTtl);
        InventoryReservation reservation =
                InventoryReservation.create(command.orderId(), expiresAt);

        plan.forEach((item, quantity) -> {
            item.reserve(quantity);
            reservation.addItem(item, quantity);

            inventoryMovementRepository.save(InventoryMovement.record(
                    item,
                    InventoryMovementType.RESERVATION,
                    quantity,
                    command.orderId().toString(),
                    "Reserved for order"
            ));
        });

        return reservationRepository.save(reservation);
    }

    /**
     * Gives an order's held stock back to the available pool. Safe to call for
     * an order that holds nothing.
     *
     * @return true if a reservation was actually released
     */
    @Transactional
    public boolean releaseForOrder(UUID orderId) {
        return reservationRepository
                .findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE)
                .map(reservation -> {
                    returnStock(
                            reservation,
                            InventoryMovementType.RESERVATION_RELEASE,
                            "Released for cancelled order"
                    );
                    reservation.release();

                    return true;
                })
                .orElse(false);
    }

    /**
     * Consumes an order's held stock: the units leave the warehouse rather than
     * returning to the available pool.
     */
    @Transactional
    public InventoryReservation confirmForOrder(UUID orderId) {
        InventoryReservation reservation = reservationRepository
                .findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE)
                .orElseThrow(() -> new ReservationNotFoundException(orderId));

        lockItemsOf(reservation).forEach((item, quantity) ->
                item.confirmReservation(quantity)
        );

        reservation.confirm();

        return reservation;
    }

    @Transactional(readOnly = true)
    public InventoryReservation getActiveForOrder(UUID orderId) {
        return reservationRepository
                .findByOrderIdAndStatus(orderId, ReservationStatus.ACTIVE)
                .orElseThrow(() -> new ReservationNotFoundException(orderId));
    }

    @Transactional(readOnly = true)
    public List<InventoryReservation> getAllForOrder(UUID orderId) {
        return reservationRepository
                .findAllByOrderIdOrderByCreatedAtDesc(orderId);
    }

    /**
     * Reservations whose hold has lapsed. Sprint 17 turns these into EXPIRED on
     * a schedule; Sprint 4 only makes them findable.
     */
    @Transactional(readOnly = true)
    public List<InventoryReservation> findLapsed(OffsetDateTime instant) {
        return reservationRepository.findAllByStatusAndExpiresAtBefore(
                ReservationStatus.ACTIVE,
                instant
        );
    }

    private void returnStock(
            InventoryReservation reservation,
            InventoryMovementType movementType,
            String note
    ) {
        lockItemsOf(reservation).forEach((item, quantity) -> {
            item.releaseReservation(quantity);

            inventoryMovementRepository.save(InventoryMovement.record(
                    item,
                    movementType,
                    quantity,
                    reservation.getOrderId().toString(),
                    note
            ));
        });
    }

    /**
     * Re-reads the reservation's inventory rows under a write lock, in the same
     * id order the reserve path uses.
     */
    private Map<InventoryItem, Integer> lockItemsOf(
            InventoryReservation reservation
    ) {
        Map<UUID, Integer> quantityByItemId = reservation.getItems()
                .stream()
                .collect(Collectors.toMap(
                        InventoryReservationItem::getInventoryItemId,
                        InventoryReservationItem::getQuantity,
                        Integer::sum
                ));

        Map<InventoryItem, Integer> locked = new LinkedHashMap<>();

        inventoryItemRepository.lockAllByIds(quantityByItemId.keySet())
                .forEach(item ->
                        locked.put(item, quantityByItemId.get(item.getId()))
                );

        return locked;
    }

    /**
     * Picks the single warehouse that will supply a line.
     *
     * <p>A line is never split across warehouses — that is a shipment concern
     * (Sprint 11). The warehouse with the most available stock is preferred, so
     * the fullest one drains first and small pockets of stock are left intact.
     */
    private InventoryItem chooseWarehouseFor(
            ReserveStockLine line,
            Map<UUID, List<InventoryItem>> itemsByVariant
    ) {
        return itemsByVariant
                .getOrDefault(line.productVariantId(), List.of())
                .stream()
                .filter(item -> item.getAvailableQuantity() >= line.quantity())
                .max(Comparator
                        .comparingInt(InventoryItem::getAvailableQuantity)
                        .thenComparing(InventoryItem::getId))
                .orElseThrow(() -> new NoInventoryForVariantException(
                        line.productVariantId(),
                        line.quantity()
                ));
    }

    /**
     * Collapses repeated variants into one line, so a request cannot dodge the
     * availability check by splitting the same variant across several lines.
     */
    private List<ReserveStockLine> mergeLinesByVariant(
            List<ReserveStockLine> lines
    ) {
        Map<UUID, Integer> totals = lines.stream()
                .collect(Collectors.toMap(
                        ReserveStockLine::productVariantId,
                        ReserveStockLine::quantity,
                        Integer::sum,
                        LinkedHashMap::new
                ));

        return totals.entrySet()
                .stream()
                .map(entry ->
                        new ReserveStockLine(entry.getKey(), entry.getValue())
                )
                .collect(Collectors.toCollection(ArrayList::new));
    }
}
