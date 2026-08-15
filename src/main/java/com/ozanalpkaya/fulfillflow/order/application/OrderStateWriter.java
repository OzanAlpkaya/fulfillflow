package com.ozanalpkaya.fulfillflow.order.application;

import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotFoundException;
import com.ozanalpkaya.fulfillflow.order.persistence.OrderRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Commits a change to an order's state, each call in its own transaction.
 *
 * <p>This lives in a separate bean on purpose. {@link OrderService#reserveInventory}
 * has to commit the cancellation of an order whose reservation just rolled back,
 * which means the two must be different transactions. Calling a
 * {@code @Transactional} method on {@code this} would go straight to the
 * implementation and bypass the proxy, so no transaction would start at all —
 * the same reason Sprint 2 put {@code InventoryStockUpdater} in its own bean.
 */
@Component
public class OrderStateWriter {

    private final OrderRepository orderRepository;
    private final ReservationService reservationService;

    public OrderStateWriter(
            OrderRepository orderRepository,
            ReservationService reservationService
    ) {
        this.orderRepository = orderRepository;
        this.reservationService = reservationService;
    }

    @Transactional
    public Order transitionTo(UUID orderId, OrderStatus target) {
        Order order = load(orderId);

        order.transitionTo(target);

        return order;
    }

    /**
     * Cancels the order and hands back any stock it was holding. Both happen in
     * this one transaction: an order must never end up cancelled while its stock
     * is still reserved.
     */
    @Transactional
    public Order cancel(UUID orderId, String reason) {
        Order order = load(orderId);

        order.cancel(reason);
        reservationService.releaseForOrder(orderId);

        return order;
    }

    private Order load(UUID orderId) {
        return orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }
}
