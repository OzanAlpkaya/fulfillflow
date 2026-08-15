package com.ozanalpkaya.fulfillflow.inventory.application;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Covers the acceptance criterion "every stock change produces a movement
 * record" at the unit level; {@code InventoryApiIntegrationTest} confirms the
 * same end to end.
 */
@ExtendWith(MockitoExtension.class)
class InventoryStockUpdaterTest {

    private static final UUID ITEM_ID = UUID.randomUUID();

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @InjectMocks
    private InventoryStockUpdater inventoryStockUpdater;

    private InventoryItem givenItemWith(int availableQuantity) {
        InventoryItem item = InventoryItem.create(
                UUID.randomUUID(),
                UUID.randomUUID(),
                availableQuantity
        );

        when(inventoryItemRepository.findById(ITEM_ID))
                .thenReturn(Optional.of(item));

        return item;
    }

    private InventoryMovement capturedMovement() {
        ArgumentCaptor<InventoryMovement> captor =
                ArgumentCaptor.forClass(InventoryMovement.class);
        verify(inventoryMovementRepository).save(captor.capture());

        return captor.getValue();
    }

    @Test
    void shouldRecordAStockInMovement() {
        InventoryItem item = givenItemWith(10);

        inventoryStockUpdater.increaseStock(
                new StockChangeCommand(ITEM_ID, 5, "PO-1", "Restock")
        );

        assertThat(item.getAvailableQuantity()).isEqualTo(15);

        InventoryMovement movement = capturedMovement();
        assertThat(movement.getMovementType())
                .isEqualTo(InventoryMovementType.STOCK_IN);
        assertThat(movement.getQuantity()).isEqualTo(5);
        assertThat(movement.getAvailableQuantityAfter()).isEqualTo(15);
        assertThat(movement.getReference()).isEqualTo("PO-1");
        assertThat(movement.getNote()).isEqualTo("Restock");
    }

    @Test
    void shouldRecordAStockOutMovement() {
        InventoryItem item = givenItemWith(10);

        inventoryStockUpdater.decreaseStock(
                new StockChangeCommand(ITEM_ID, 4, null, null)
        );

        assertThat(item.getAvailableQuantity()).isEqualTo(6);

        InventoryMovement movement = capturedMovement();
        assertThat(movement.getMovementType())
                .isEqualTo(InventoryMovementType.STOCK_OUT);
        assertThat(movement.getQuantity()).isEqualTo(4);
        assertThat(movement.getAvailableQuantityAfter()).isEqualTo(6);
    }

    @Test
    void shouldRecordTheCorrectionSizeForAnAdjustment() {
        InventoryItem item = givenItemWith(10);

        inventoryStockUpdater.adjustStock(
                new StockChangeCommand(ITEM_ID, 4, null, "Stock count")
        );

        assertThat(item.getAvailableQuantity()).isEqualTo(4);

        InventoryMovement movement = capturedMovement();
        assertThat(movement.getMovementType())
                .isEqualTo(InventoryMovementType.ADJUSTMENT);
        assertThat(movement.getQuantity())
                .as("the movement records the size of the correction")
                .isEqualTo(6);
        assertThat(movement.getAvailableQuantityAfter()).isEqualTo(4);
    }

    @Test
    void shouldNotRecordAMovementWhenTheStockChangeIsRejected() {
        givenItemWith(3);

        assertThatExceptionOfType(InsufficientStockException.class)
                .isThrownBy(() -> inventoryStockUpdater.decreaseStock(
                        new StockChangeCommand(ITEM_ID, 4, null, null)
                ));

        verify(inventoryMovementRepository, never())
                .save(any(InventoryMovement.class));
    }

    @Test
    void shouldFailWhenTheInventoryItemDoesNotExist() {
        when(inventoryItemRepository.findById(ITEM_ID))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(InventoryItemNotFoundException.class)
                .isThrownBy(() -> inventoryStockUpdater.increaseStock(
                        new StockChangeCommand(ITEM_ID, 5, null, null)
                ));

        verify(inventoryMovementRepository, never())
                .save(any(InventoryMovement.class));
    }
}
