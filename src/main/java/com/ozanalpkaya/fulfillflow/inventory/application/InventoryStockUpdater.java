package com.ozanalpkaya.fulfillflow.inventory.application;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Performs exactly one attempt at a stock change, in its own transaction.
 *
 * <p>Retrying lives in {@link InventoryService} rather than here: a retry has to
 * re-read the row in a <em>new</em> transaction, so it cannot happen inside this
 * one. Each method flushes before returning so an optimistic-locking conflict
 * surfaces here, deterministically, instead of at commit time.
 */
@Component
public class InventoryStockUpdater {

    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository inventoryMovementRepository;

    public InventoryStockUpdater(
            InventoryItemRepository inventoryItemRepository,
            InventoryMovementRepository inventoryMovementRepository
    ) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.inventoryMovementRepository = inventoryMovementRepository;
    }

    @Transactional
    public InventoryItem increaseStock(StockChangeCommand command) {
        InventoryItem item = load(command.inventoryItemId());

        item.increaseStock(command.quantity());

        return applyAndRecord(
                item,
                InventoryMovementType.STOCK_IN,
                command.quantity(),
                command.reference(),
                command.note()
        );
    }

    @Transactional
    public InventoryItem decreaseStock(StockChangeCommand command) {
        InventoryItem item = load(command.inventoryItemId());

        item.decreaseStock(command.quantity());

        return applyAndRecord(
                item,
                InventoryMovementType.STOCK_OUT,
                command.quantity(),
                command.reference(),
                command.note()
        );
    }

    @Transactional
    public InventoryItem adjustStock(StockChangeCommand command) {
        InventoryItem item = load(command.inventoryItemId());

        int delta = item.adjustTo(command.quantity());

        return applyAndRecord(
                item,
                InventoryMovementType.ADJUSTMENT,
                delta,
                command.reference(),
                command.note()
        );
    }

    /**
     * Flushes the mutated item so the version check runs now, then writes the
     * movement row. If the version check fails nothing is recorded.
     */
    private InventoryItem applyAndRecord(
            InventoryItem item,
            InventoryMovementType movementType,
            int quantity,
            String reference,
            String note
    ) {
        inventoryItemRepository.flush();

        InventoryMovement movement = InventoryMovement.record(
                item,
                movementType,
                quantity,
                reference,
                note
        );

        inventoryMovementRepository.save(movement);

        return item;
    }

    private InventoryItem load(UUID inventoryItemId) {
        return inventoryItemRepository.findById(inventoryItemId)
                .orElseThrow(() ->
                        new InventoryItemNotFoundException(inventoryItemId)
                );
    }
}
