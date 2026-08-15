package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Sprint 4 critical scenario: two orders placed at the same moment when
 * there is only one unit of stock.
 *
 * <p>Where Sprint 2's concurrency test could only assert the end state, these
 * assert an outcome that is <em>deterministic</em> — pessimistic locking means
 * exactly one contender wins rather than "probably one".
 */
class ReservationConcurrencyIntegrationTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private ReservationTestFixtures fixtures;

    private InventoryItem stockOf(UUID variantId) {
        return inventoryService.getByProductVariant(variantId).getFirst();
    }

    /**
     * Releases every task at once so the reservations genuinely overlap.
     */
    private <T> List<Future<T>> runSimultaneously(List<Callable<T>> tasks)
            throws InterruptedException {

        CountDownLatch startSignal = new CountDownLatch(1);
        CountDownLatch ready = new CountDownLatch(tasks.size());
        List<Future<T>> results = new ArrayList<>();

        try (ExecutorService executor =
                     Executors.newFixedThreadPool(tasks.size())) {

            for (Callable<T> task : tasks) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    startSignal.await();

                    return task.call();
                }));
            }

            ready.await(10, TimeUnit.SECONDS);
            startSignal.countDown();
        }

        return results;
    }

    /**
     * @return true if the reservation succeeded, false if stock was short
     */
    private Callable<Boolean> reserving(UUID orderId) {
        return () -> {
            try {
                orderService.reserveInventory(orderId);

                return true;
            } catch (RuntimeException shortOfStock) {
                return false;
            }
        };
    }

    private int countSucceeded(List<Future<Boolean>> results) throws Exception {
        int succeeded = 0;

        for (Future<Boolean> result : results) {
            if (result.get(20, TimeUnit.SECONDS)) {
                succeeded++;
            }
        }

        return succeeded;
    }

    // --- the ROADMAP scenario -----------------------------------------------

    @Test
    void twoOrdersRacingForOneUnitShouldLeaveExactlyOneWinner()
            throws Exception {

        UUID variantId = fixtures.createStockedVariant("10.00", 1);
        UUID firstOrder = fixtures.createOrderFor(variantId, 1);
        UUID secondOrder = fixtures.createOrderFor(variantId, 1);

        int succeeded = countSucceeded(runSimultaneously(List.of(
                reserving(firstOrder),
                reserving(secondOrder)
        )));

        assertThat(succeeded)
                .as("only one order can have the single unit")
                .isEqualTo(1);

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity())
                .as("stock never goes negative")
                .isZero();
        assertThat(item.getReservedQuantity())
                .as("the winner holds the unit")
                .isEqualTo(1);

        List<OrderStatus> statuses = List.of(
                orderService.getById(firstOrder).getStatus(),
                orderService.getById(secondOrder).getStatus()
        );

        assertThat(statuses)
                .as("one order reserved, the loser was cancelled")
                .containsExactlyInAnyOrder(
                        OrderStatus.INVENTORY_RESERVED,
                        OrderStatus.CANCELLED
                );
    }

    @Test
    void manyOrdersRacingForLimitedStockShouldNotOversell() throws Exception {
        UUID variantId = fixtures.createStockedVariant("10.00", 5);

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tasks.add(reserving(fixtures.createOrderFor(variantId, 2)));
        }

        int succeeded = countSucceeded(runSimultaneously(tasks));

        assertThat(succeeded)
                .as("only two 2-unit reservations fit in 5 units")
                .isEqualTo(2);

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity()).isEqualTo(1);
        assertThat(item.getReservedQuantity()).isEqualTo(4);
        assertThat(item.getAvailableQuantity() + item.getReservedQuantity())
                .as("no stock was created or destroyed")
                .isEqualTo(5);
    }

    /**
     * Two orders reserving the same two variants in opposite order. Without a
     * stable lock ordering this is the classic deadlock; the repository sorts by
     * inventory item id so both transactions queue the same way.
     */
    @Test
    void ordersReservingTheSameVariantsInOppositeOrderShouldNotDeadlock()
            throws Exception {

        UUID variantA = fixtures.createStockedVariant("10.00", 20);
        UUID variantB = fixtures.createStockedVariant("20.00", 20);

        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < 6; i++) {
            UUID abOrder = fixtures.createOrderFor(
                    fixtures.createCustomer(),
                    List.of(
                            new CreateOrderLineCommand(variantA, 1),
                            new CreateOrderLineCommand(variantB, 1)
                    )
            );
            UUID baOrder = fixtures.createOrderFor(
                    fixtures.createCustomer(),
                    List.of(
                            new CreateOrderLineCommand(variantB, 1),
                            new CreateOrderLineCommand(variantA, 1)
                    )
            );

            tasks.add(reserving(abOrder));
            tasks.add(reserving(baOrder));
        }

        int succeeded = countSucceeded(runSimultaneously(tasks));

        assertThat(succeeded)
                .as("stock is plentiful, so every order should get its hold")
                .isEqualTo(12);

        assertThat(stockOf(variantA).getReservedQuantity()).isEqualTo(12);
        assertThat(stockOf(variantB).getReservedQuantity()).isEqualTo(12);
    }

    @Test
    void cancellingWhileOthersReserveShouldReturnStockCleanly()
            throws Exception {

        UUID variantId = fixtures.createStockedVariant("10.00", 4);

        UUID holder = fixtures.createOrderFor(variantId, 4);
        orderService.reserveInventory(holder);

        UUID waiting = fixtures.createOrderFor(variantId, 4);

        List<Future<Boolean>> results = runSimultaneously(List.of(
                () -> {
                    orderService.cancel(holder, "releasing");

                    return true;
                },
                reserving(waiting)
        ));

        for (Future<Boolean> result : results) {
            result.get(20, TimeUnit.SECONDS);
        }

        InventoryItem item = stockOf(variantId);

        assertThat(item.getAvailableQuantity() + item.getReservedQuantity())
                .as("all four units are accounted for either way")
                .isEqualTo(4);

        Order holderOrder = orderService.getById(holder);
        assertThat(holderOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }
}
