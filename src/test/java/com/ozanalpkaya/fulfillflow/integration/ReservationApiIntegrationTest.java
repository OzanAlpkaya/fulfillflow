package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.domain.ReservationStatus;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private OrderService orderService;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private ReservationService reservationService;

    @Autowired
    private ReservationTestFixtures fixtures;

    private InventoryItem stockOf(UUID variantId) {
        return inventoryService.getByProductVariant(variantId).getFirst();
    }

    // --- reserving ----------------------------------------------------------

    @Test
    void shouldReserveStockAndMoveTheOrderToInventoryReserved() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 3);

        restTestClient.post()
                .uri("/api/orders/{id}/reserve", orderId)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("INVENTORY_RESERVED");

        assertThat(reservationService.getActiveForOrder(orderId).getStatus())
                .isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void reservingShouldMoveStockFromAvailableToReserved() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 3);

        orderService.reserveInventory(orderId);

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity()).isEqualTo(7);
        assertThat(item.getReservedQuantity()).isEqualTo(3);
        assertThat(item.getAvailableQuantity() + item.getReservedQuantity())
                .as("reserving moves stock, it does not create or destroy it")
                .isEqualTo(10);
    }

    @Test
    void reservingShouldWriteAReservationMovement() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 2);

        orderService.reserveInventory(orderId);

        UUID inventoryItemId = reservationService.getActiveForOrder(orderId)
                .getItems()
                .getFirst()
                .getInventoryItemId();

        assertThat(inventoryService.getMovements(inventoryItemId))
                .anySatisfy(movement -> {
                    assertThat(movement.getMovementType())
                            .isEqualTo(InventoryMovementType.RESERVATION);
                    assertThat(movement.getQuantity()).isEqualTo(2);
                    assertThat(movement.getReference())
                            .isEqualTo(orderId.toString());
                });
    }

    @Test
    void shouldCancelTheOrderWhenStockIsShort() {
        UUID variantId = fixtures.createStockedVariant("10.00", 2);
        UUID orderId = fixtures.createOrderFor(variantId, 5);

        restTestClient.post()
                .uri("/api/orders/{id}/reserve", orderId)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Insufficient stock to reserve")
                .jsonPath("$.requestedQuantity").isEqualTo(5);

        assertThat(orderService.getById(orderId).getStatus())
                .as("a reservation that cannot be met cancels the order")
                .isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void aFailedReservationShouldLeaveStockUntouched() {
        UUID variantId = fixtures.createStockedVariant("10.00", 2);
        UUID orderId = fixtures.createOrderFor(variantId, 5);

        restTestClient.post()
                .uri("/api/orders/{id}/reserve", orderId)
                .exchange()
                .expectStatus().isEqualTo(409);

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity()).isEqualTo(2);
        assertThat(item.getReservedQuantity()).isZero();
    }

    @Test
    void shouldRejectReservingTheSameOrderTwice() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 1);

        orderService.reserveInventory(orderId);

        restTestClient.post()
                .uri("/api/orders/{id}/reserve", orderId)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title")
                .isEqualTo("Invalid order status transition");
    }

    @Test
    void shouldReturnNotFoundForAnUnknownOrder() {
        restTestClient.post()
                .uri("/api/orders/{id}/reserve", UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not found");
    }

    // --- no partial reservation ---------------------------------------------

    @Test
    void shouldReserveNothingWhenOneLineOfSeveralCannotBeMet() {
        UUID plentiful = fixtures.createStockedVariant("10.00", 50);
        UUID scarce = fixtures.createStockedVariant("20.00", 1);

        UUID orderId = fixtures.createOrderFor(
                fixtures.createCustomer(),
                List.of(
                        new CreateOrderLineCommand(plentiful, 5),
                        new CreateOrderLineCommand(scarce, 10)
                )
        );

        restTestClient.post()
                .uri("/api/orders/{id}/reserve", orderId)
                .exchange()
                .expectStatus().isEqualTo(409);

        assertThat(stockOf(plentiful))
                .satisfies(item -> {
                    assertThat(item.getReservedQuantity())
                            .as("the line that could be met must not be held")
                            .isZero();
                    assertThat(item.getAvailableQuantity()).isEqualTo(50);
                });
    }

    // --- releasing ----------------------------------------------------------

    @Test
    void cancellingShouldReturnReservedStock() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 4);

        orderService.reserveInventory(orderId);

        restTestClient.post()
                .uri("/api/orders/{id}/cancel", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "customer changed their mind"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CANCELLED");

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity()).isEqualTo(10);
        assertThat(item.getReservedQuantity()).isZero();
    }

    @Test
    void cancellingShouldWriteAReleaseMovementAndCloseTheReservation() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 4);

        orderService.reserveInventory(orderId);
        UUID inventoryItemId = reservationService.getActiveForOrder(orderId)
                .getItems()
                .getFirst()
                .getInventoryItemId();

        orderService.cancel(orderId, "no longer wanted");

        assertThat(inventoryService.getMovements(inventoryItemId))
                .anySatisfy(movement -> assertThat(movement.getMovementType())
                        .isEqualTo(InventoryMovementType.RESERVATION_RELEASE));

        assertThat(reservationService.getAllForOrder(orderId).getFirst()
                .getStatus())
                .isEqualTo(ReservationStatus.RELEASED);
    }

    @Test
    void cancellingAnUnreservedOrderShouldStillWork() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 4);

        orderService.cancel(orderId, "changed mind before reserving");

        assertThat(orderService.getById(orderId).getStatus())
                .isEqualTo(OrderStatus.CANCELLED);
        assertThat(stockOf(variantId).getAvailableQuantity()).isEqualTo(10);
    }

    // --- confirming ---------------------------------------------------------

    @Test
    void confirmingShouldConsumeTheReservedStock() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 4);

        orderService.reserveInventory(orderId);
        reservationService.confirmForOrder(orderId);

        InventoryItem item = stockOf(variantId);

        assertThat(item.getReservedQuantity()).isZero();
        assertThat(item.getAvailableQuantity())
                .as("confirmed units have left the warehouse")
                .isEqualTo(6);
    }

    // --- expiry data (Sprint 17 sweeps it) ----------------------------------

    @Test
    void anActiveReservationShouldCarryAFutureExpiry() {
        UUID variantId = fixtures.createStockedVariant("10.00", 10);
        UUID orderId = fixtures.createOrderFor(variantId, 1);

        orderService.reserveInventory(orderId);

        assertThat(reservationService.getActiveForOrder(orderId).getExpiresAt())
                .isAfter(java.time.OffsetDateTime.now());
    }
}
