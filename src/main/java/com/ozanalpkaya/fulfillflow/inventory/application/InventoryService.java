package com.ozanalpkaya.fulfillflow.inventory.application;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryConcurrentUpdateException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.product.application.ProductVariantSummary;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseService;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseSummary;
import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/**
 * Public entry point for the inventory module.
 *
 * <p>The stock-change methods are deliberately <strong>not</strong> transactional:
 * they wrap {@link InventoryStockUpdater} in a bounded retry, and each retry has
 * to run in a fresh transaction to re-read the row's current version.
 *
 * <p>Warehouses and product variants are checked through the owning modules'
 * application services — this module never touches their repositories.
 */
@Service
public class InventoryService {

    private static final Logger log =
            LoggerFactory.getLogger(InventoryService.class);

    static final int MAX_ATTEMPTS = 5;

    /**
     * Base backoff between attempts. Retrying immediately makes contending
     * threads collide again on the next attempt, so each retry waits a short,
     * jittered interval to let the winner commit first.
     */
    private static final long RETRY_BACKOFF_MILLIS = 10L;

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final InventoryStockUpdater inventoryStockUpdater;
    private final WarehouseService warehouseService;
    private final ProductService productService;

    public InventoryService(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository,
            InventoryStockUpdater inventoryStockUpdater,
            WarehouseService warehouseService,
            ProductService productService
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
        this.inventoryStockUpdater = inventoryStockUpdater;
        this.warehouseService = warehouseService;
        this.productService = productService;
    }

    @Transactional
    public InventoryItem createItem(CreateInventoryItemCommand command) {
        WarehouseSummary warehouse = warehouseService
                .findSummaryById(command.warehouseId())
                .orElseThrow(() ->
                        new WarehouseNotFoundException(command.warehouseId())
                );

        ProductVariantSummary variant = productService
                .findVariantSummaryById(command.productVariantId())
                .orElseThrow(() ->
                        new ProductVariantNotFoundException(
                                command.productVariantId()
                        )
                );

        boolean alreadyExists = inventoryItemRepository
                .existsByWarehouseIdAndProductVariantId(
                        warehouse.id(),
                        variant.id()
                );

        if (alreadyExists) {
            throw new InventoryItemAlreadyExistsException(
                    warehouse.id(),
                    variant.id()
            );
        }

        InventoryItem item = InventoryItem.create(
                warehouse.id(),
                variant.id(),
                command.initialQuantity()
        );

        InventoryItem savedItem = inventoryItemRepository.save(item);

        if (command.initialQuantity() > 0) {
            inventoryMovementRepository.save(
                    InventoryMovement.record(
                            savedItem,
                            InventoryMovementType.STOCK_IN,
                            command.initialQuantity(),
                            null,
                            "Opening stock"
                    )
            );
        }

        return savedItem;
    }

    public InventoryItem increaseStock(StockChangeCommand command) {
        return withRetry(
                command.inventoryItemId(),
                () -> inventoryStockUpdater.increaseStock(command)
        );
    }

    public InventoryItem decreaseStock(StockChangeCommand command) {
        return withRetry(
                command.inventoryItemId(),
                () -> inventoryStockUpdater.decreaseStock(command)
        );
    }

    public InventoryItem adjustStock(StockChangeCommand command) {
        return withRetry(
                command.inventoryItemId(),
                () -> inventoryStockUpdater.adjustStock(command)
        );
    }

    @Transactional(readOnly = true)
    public InventoryItem getById(UUID inventoryItemId) {
        return inventoryItemRepository.findById(inventoryItemId)
                .orElseThrow(() ->
                        new InventoryItemNotFoundException(inventoryItemId)
                );
    }

    @Transactional(readOnly = true)
    public InventoryItem getByWarehouseAndVariant(
            UUID warehouseId,
            UUID productVariantId
    ) {
        return inventoryItemRepository
                .findByWarehouseIdAndProductVariantId(
                        warehouseId,
                        productVariantId
                )
                .orElseThrow(() ->
                        new InventoryItemNotFoundException(
                                warehouseId,
                                productVariantId
                        )
                );
    }

    /**
     * Every warehouse's stock of one variant.
     */
    @Transactional(readOnly = true)
    public List<InventoryItem> getByProductVariant(UUID productVariantId) {
        return inventoryItemRepository
                .findAllByProductVariantIdOrderByCreatedAtAsc(productVariantId);
    }

    @Transactional(readOnly = true)
    public List<InventoryItem> getByWarehouse(UUID warehouseId) {
        return inventoryItemRepository
                .findAllByWarehouseIdOrderByCreatedAtAsc(warehouseId);
    }

    @Transactional(readOnly = true)
    public List<InventoryMovement> getMovements(UUID inventoryItemId) {
        if (!inventoryItemRepository.existsById(inventoryItemId)) {
            throw new InventoryItemNotFoundException(inventoryItemId);
        }

        return inventoryMovementRepository
                .findAllByInventoryItemIdOrderByCreatedAtDesc(inventoryItemId);
    }

    /**
     * Runs {@code attempt} until it commits or the retry budget runs out. Only
     * version conflicts are retried — a business failure such as insufficient
     * stock propagates on the first attempt.
     */
    private <T> T withRetry(UUID inventoryItemId, Supplier<T> attempt) {
        OptimisticLockingFailureException lastFailure = null;

        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            if (i > 0) {
                backOff(inventoryItemId, i);
            }

            try {
                return attempt.get();
            } catch (OptimisticLockingFailureException failure) {
                lastFailure = failure;

                boolean hasAttemptsLeft = i < MAX_ATTEMPTS - 1;

                log.warn(
                        "Version conflict on inventory item {} (attempt {}/{}){}",
                        inventoryItemId,
                        i + 1,
                        MAX_ATTEMPTS,
                        hasAttemptsLeft
                                ? ", retrying"
                                : ", retry budget exhausted"
                );
            }
        }

        throw new InventoryConcurrentUpdateException(
                inventoryItemId,
                MAX_ATTEMPTS,
                lastFailure
        );
    }

    private void backOff(UUID inventoryItemId, int attemptNumber) {
        long jitter = ThreadLocalRandom.current()
                .nextLong(RETRY_BACKOFF_MILLIS);

        try {
            Thread.sleep(RETRY_BACKOFF_MILLIS * attemptNumber + jitter);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();

            throw new InventoryConcurrentUpdateException(
                    inventoryItemId,
                    attemptNumber,
                    interrupted
            );
        }
    }
}
