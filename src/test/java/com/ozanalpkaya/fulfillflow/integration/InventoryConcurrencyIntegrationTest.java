package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.application.CreateInventoryItemCommand;
import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.inventory.application.StockChangeCommand;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Verifies the Sprint 2 acceptance criteria for concurrency: two simultaneous
 * stock updates must not lose an update, and a version conflict must be resolved
 * by the bounded retry rather than silently dropped.
 */
class InventoryConcurrencyIntegrationTest extends IntegrationTestBase {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryMovementRepository inventoryMovementRepository;

    @Autowired
    private InventoryItemRepository inventoryItemRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private InventoryTestFixtures fixtures;

    private UUID createItemWith(int initialQuantity) {
        return inventoryService.createItem(new CreateInventoryItemCommand(
                fixtures.createWarehouse(),
                fixtures.createProductVariant(),
                initialQuantity
        )).getId();
    }

    /**
     * Releases every task at the same instant so the updates genuinely overlap,
     * then returns each task's outcome.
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
     * Proves the optimistic lock is genuinely active: without this the
     * concurrency tests below would still pass even if {@code @Version} were not
     * mapped to the database column, because they only assert the end state.
     */
    @Test
    void shouldRejectAStaleWriteThroughTheVersionColumn() {
        UUID itemId = createItemWith(10);

        InventoryItem stale = transactionTemplate.execute(status ->
                inventoryItemRepository.findById(itemId).orElseThrow()
        );

        assertThat(stale).isNotNull();
        assertThat(stale.getVersion()).isZero();

        inventoryService.increaseStock(
                new StockChangeCommand(itemId, 5, null, null));

        assertThatExceptionOfType(ObjectOptimisticLockingFailureException.class)
                .as("a write built on a superseded version must be rejected")
                .isThrownBy(() -> transactionTemplate.execute(status -> {
                    stale.increaseStock(7);

                    return inventoryItemRepository.saveAndFlush(stale);
                }));

        assertThat(inventoryService.getById(itemId).getAvailableQuantity())
                .as("the rejected write must not have landed")
                .isEqualTo(15);
    }

    @Test
    void shouldNotLoseAnUpdateWhenTwoStockIncreasesCollide() throws Exception {
        UUID itemId = createItemWith(0);

        List<Future<InventoryItem>> results = runSimultaneously(List.of(
                () -> inventoryService.increaseStock(
                        new StockChangeCommand(itemId, 10, "A", null)),
                () -> inventoryService.increaseStock(
                        new StockChangeCommand(itemId, 10, "B", null))
        ));

        for (Future<InventoryItem> result : results) {
            result.get(10, TimeUnit.SECONDS);
        }

        assertThat(inventoryService.getById(itemId).getAvailableQuantity())
                .as("both increases must survive the version conflict")
                .isEqualTo(20);

        assertThat(inventoryMovementRepository.countByInventoryItemId(itemId))
                .as("each applied change writes exactly one movement row")
                .isEqualTo(2);
    }

    @Test
    void shouldNotLoseAnUpdateAcrossManyConcurrentChanges() throws Exception {
        UUID itemId = createItemWith(100);

        List<Callable<InventoryItem>> tasks = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            tasks.add(() -> inventoryService.increaseStock(
                    new StockChangeCommand(itemId, 5, null, null)));
            tasks.add(() -> inventoryService.decreaseStock(
                    new StockChangeCommand(itemId, 3, null, null)));
        }

        List<Future<InventoryItem>> results = runSimultaneously(tasks);

        for (Future<InventoryItem> result : results) {
            result.get(10, TimeUnit.SECONDS);
        }

        assertThat(inventoryService.getById(itemId).getAvailableQuantity())
                .as("100 + 4*5 - 4*3")
                .isEqualTo(108);

        assertThat(inventoryMovementRepository.countByInventoryItemId(itemId))
                .as("opening stock plus one row per applied change")
                .isEqualTo(9);
    }

    @Test
    void shouldNeverOversellWhenConcurrentDecreasesRaceForTheLastUnits()
            throws Exception {

        UUID itemId = createItemWith(5);

        List<Callable<Boolean>> tasks = new ArrayList<>();

        for (int i = 0; i < 4; i++) {
            tasks.add(() -> {
                try {
                    inventoryService.decreaseStock(
                            new StockChangeCommand(itemId, 2, null, null));

                    return true;
                } catch (InsufficientStockException expected) {
                    return false;
                }
            });
        }

        List<Future<Boolean>> results = runSimultaneously(tasks);

        AtomicInteger succeeded = new AtomicInteger();

        for (Future<Boolean> result : results) {
            if (result.get(10, TimeUnit.SECONDS)) {
                succeeded.incrementAndGet();
            }
        }

        assertThat(succeeded.get())
                .as("only two of the four 2-unit decreases fit in 5 units")
                .isEqualTo(2);

        assertThat(inventoryService.getById(itemId).getAvailableQuantity())
                .as("stock can never go below zero")
                .isEqualTo(1);
    }
}
