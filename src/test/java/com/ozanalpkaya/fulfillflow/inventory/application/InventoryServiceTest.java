package com.ozanalpkaya.fulfillflow.inventory.application;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovementType;
import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryConcurrentUpdateException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryItemRepository;
import com.ozanalpkaya.fulfillflow.inventory.persistence.InventoryMovementRepository;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.product.application.ProductVariantSummary;
import com.ozanalpkaya.fulfillflow.product.domain.ProductStatus;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseService;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseSummary;
import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    private static final UUID WAREHOUSE_ID = UUID.randomUUID();
    private static final UUID VARIANT_ID = UUID.randomUUID();
    private static final UUID ITEM_ID = UUID.randomUUID();

    @Mock
    private InventoryItemRepository inventoryItemRepository;

    @Mock
    private InventoryMovementRepository inventoryMovementRepository;

    @Mock
    private InventoryStockUpdater inventoryStockUpdater;

    @Mock
    private WarehouseService warehouseService;

    @Mock
    private ProductService productService;

    @InjectMocks
    private InventoryService inventoryService;

    private StockChangeCommand command;

    @BeforeEach
    void setUp() {
        command = new StockChangeCommand(ITEM_ID, 10, null, null);
    }

    private InventoryItem anItem(int availableQuantity) {
        return InventoryItem.create(
                WAREHOUSE_ID,
                VARIANT_ID,
                availableQuantity
        );
    }

    private ObjectOptimisticLockingFailureException aVersionConflict() {
        return new ObjectOptimisticLockingFailureException(
                InventoryItem.class,
                ITEM_ID
        );
    }

    // --- optimistic locking retry -------------------------------------------

    @Test
    void shouldRetryAfterVersionConflictAndSucceed() {
        InventoryItem expected = anItem(20);

        when(inventoryStockUpdater.increaseStock(command))
                .thenThrow(aVersionConflict())
                .thenReturn(expected);

        InventoryItem result = inventoryService.increaseStock(command);

        assertThat(result).isSameAs(expected);
        verify(inventoryStockUpdater, times(2)).increaseStock(command);
    }

    @Test
    void shouldUseItsFullRetryBudgetBeforeGivingUp() {
        InventoryItem expected = anItem(20);

        when(inventoryStockUpdater.decreaseStock(command))
                .thenThrow(aVersionConflict())
                .thenThrow(aVersionConflict())
                .thenReturn(expected);

        InventoryItem result = inventoryService.decreaseStock(command);

        assertThat(result).isSameAs(expected);
        verify(inventoryStockUpdater, times(3)).decreaseStock(command);
    }

    @Test
    void shouldFailWithConcurrentUpdateWhenRetriesAreExhausted() {
        when(inventoryStockUpdater.increaseStock(command))
                .thenThrow(aVersionConflict());

        assertThatExceptionOfType(InventoryConcurrentUpdateException.class)
                .isThrownBy(() -> inventoryService.increaseStock(command))
                .withCauseInstanceOf(
                        ObjectOptimisticLockingFailureException.class
                );

        verify(inventoryStockUpdater, times(InventoryService.MAX_ATTEMPTS))
                .increaseStock(command);
    }

    @Test
    void shouldNotRetryBusinessFailures() {
        when(inventoryStockUpdater.decreaseStock(command))
                .thenThrow(new InsufficientStockException(ITEM_ID, 3, 10));

        assertThatExceptionOfType(InsufficientStockException.class)
                .isThrownBy(() -> inventoryService.decreaseStock(command));

        verify(inventoryStockUpdater, times(1)).decreaseStock(command);
    }

    @Test
    void shouldRetryAdjustmentsToo() {
        InventoryItem expected = anItem(7);

        when(inventoryStockUpdater.adjustStock(command))
                .thenThrow(aVersionConflict())
                .thenReturn(expected);

        assertThat(inventoryService.adjustStock(command)).isSameAs(expected);
        verify(inventoryStockUpdater, times(2)).adjustStock(command);
    }

    // --- item creation ------------------------------------------------------

    @Test
    void shouldRecordAnOpeningMovementWhenCreatedWithStock() {
        givenWarehouseAndVariantExist();
        when(inventoryItemRepository.existsByWarehouseIdAndProductVariantId(
                WAREHOUSE_ID, VARIANT_ID)).thenReturn(false);
        when(inventoryItemRepository.save(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        inventoryService.createItem(new CreateInventoryItemCommand(
                WAREHOUSE_ID,
                VARIANT_ID,
                25
        ));

        ArgumentCaptor<InventoryMovement> captor =
                ArgumentCaptor.forClass(InventoryMovement.class);
        verify(inventoryMovementRepository).save(captor.capture());

        InventoryMovement movement = captor.getValue();
        assertThat(movement.getMovementType())
                .isEqualTo(InventoryMovementType.STOCK_IN);
        assertThat(movement.getQuantity()).isEqualTo(25);
        assertThat(movement.getAvailableQuantityAfter()).isEqualTo(25);
    }

    @Test
    void shouldNotRecordAnOpeningMovementWhenCreatedEmpty() {
        givenWarehouseAndVariantExist();
        when(inventoryItemRepository.existsByWarehouseIdAndProductVariantId(
                WAREHOUSE_ID, VARIANT_ID)).thenReturn(false);
        when(inventoryItemRepository.save(any(InventoryItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        inventoryService.createItem(new CreateInventoryItemCommand(
                WAREHOUSE_ID,
                VARIANT_ID,
                0
        ));

        verify(inventoryMovementRepository, never())
                .save(any(InventoryMovement.class));
    }

    @Test
    void shouldRejectADuplicateInventoryItem() {
        givenWarehouseAndVariantExist();
        when(inventoryItemRepository.existsByWarehouseIdAndProductVariantId(
                WAREHOUSE_ID, VARIANT_ID)).thenReturn(true);

        assertThatExceptionOfType(InventoryItemAlreadyExistsException.class)
                .isThrownBy(() -> inventoryService.createItem(
                        new CreateInventoryItemCommand(
                                WAREHOUSE_ID,
                                VARIANT_ID,
                                5
                        )
                ));

        verify(inventoryItemRepository, never()).save(any());
    }

    @Test
    void shouldRejectAnUnknownWarehouse() {
        when(warehouseService.findSummaryById(WAREHOUSE_ID))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(WarehouseNotFoundException.class)
                .isThrownBy(() -> inventoryService.createItem(
                        new CreateInventoryItemCommand(
                                WAREHOUSE_ID,
                                VARIANT_ID,
                                5
                        )
                ));
    }

    @Test
    void shouldRejectAnUnknownProductVariant() {
        when(warehouseService.findSummaryById(WAREHOUSE_ID))
                .thenReturn(Optional.of(aWarehouse()));
        when(productService.findVariantSummaryById(VARIANT_ID))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(ProductVariantNotFoundException.class)
                .isThrownBy(() -> inventoryService.createItem(
                        new CreateInventoryItemCommand(
                                WAREHOUSE_ID,
                                VARIANT_ID,
                                5
                        )
                ));
    }

    private void givenWarehouseAndVariantExist() {
        when(warehouseService.findSummaryById(WAREHOUSE_ID))
                .thenReturn(Optional.of(aWarehouse()));
        when(productService.findVariantSummaryById(VARIANT_ID))
                .thenReturn(Optional.of(aVariant()));
    }

    private WarehouseSummary aWarehouse() {
        return new WarehouseSummary(
                WAREHOUSE_ID,
                "ANT-01",
                "Antalya Main Warehouse",
                true
        );
    }

    private ProductVariantSummary aVariant() {
        return new ProductVariantSummary(
                VARIANT_ID,
                UUID.randomUUID(),
                "SKU-1",
                "Variant 1",
                new BigDecimal("199.90"),
                "TRY",
                true,
                ProductStatus.ACTIVE,
                true
        );
    }
}
