package com.ozanalpkaya.fulfillflow.inventory.domain;

import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InvalidStockQuantityException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class InventoryItemTest {

    private static final UUID WAREHOUSE_ID = UUID.randomUUID();
    private static final UUID PRODUCT_VARIANT_ID = UUID.randomUUID();

    private InventoryItem itemWith(int availableQuantity) {
        return InventoryItem.create(
                WAREHOUSE_ID,
                PRODUCT_VARIANT_ID,
                availableQuantity
        );
    }

    @Test
    void shouldStartWithNoReservedStock() {
        InventoryItem item = itemWith(10);

        assertThat(item.getAvailableQuantity()).isEqualTo(10);
        assertThat(item.getReservedQuantity()).isZero();
        assertThat(item.getWarehouseId()).isEqualTo(WAREHOUSE_ID);
        assertThat(item.getProductVariantId()).isEqualTo(PRODUCT_VARIANT_ID);
    }

    @Test
    void shouldRejectNegativeInitialQuantity() {
        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> itemWith(-1));
    }

    @Test
    void shouldIncreaseAvailableStock() {
        InventoryItem item = itemWith(10);

        item.increaseStock(5);

        assertThat(item.getAvailableQuantity()).isEqualTo(15);
    }

    @Test
    void shouldDecreaseAvailableStock() {
        InventoryItem item = itemWith(10);

        item.decreaseStock(4);

        assertThat(item.getAvailableQuantity()).isEqualTo(6);
    }

    @Test
    void shouldAllowDecreasingStockToExactlyZero() {
        InventoryItem item = itemWith(10);

        item.decreaseStock(10);

        assertThat(item.getAvailableQuantity()).isZero();
    }

    @Test
    void shouldRejectDecreaseThatWouldTakeStockBelowZero() {
        InventoryItem item = itemWith(3);

        assertThatExceptionOfType(InsufficientStockException.class)
                .isThrownBy(() -> item.decreaseStock(4))
                .satisfies(exception -> {
                    assertThat(exception.getAvailableQuantity()).isEqualTo(3);
                    assertThat(exception.getRequestedQuantity()).isEqualTo(4);
                });

        assertThat(item.getAvailableQuantity())
                .as("a rejected decrease must not change the stock")
                .isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -100})
    void shouldRejectNonPositiveIncreaseQuantity(int quantity) {
        InventoryItem item = itemWith(10);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.increaseStock(quantity));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -100})
    void shouldRejectNonPositiveDecreaseQuantity(int quantity) {
        InventoryItem item = itemWith(10);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.decreaseStock(quantity));
    }

    @Test
    void shouldReturnCorrectionSizeWhenAdjustingUpwards() {
        InventoryItem item = itemWith(10);

        int delta = item.adjustTo(18);

        assertThat(delta).isEqualTo(8);
        assertThat(item.getAvailableQuantity()).isEqualTo(18);
    }

    @Test
    void shouldReturnCorrectionSizeWhenAdjustingDownwards() {
        InventoryItem item = itemWith(10);

        int delta = item.adjustTo(4);

        assertThat(delta).isEqualTo(6);
        assertThat(item.getAvailableQuantity()).isEqualTo(4);
    }

    @Test
    void shouldRejectNegativeAdjustment() {
        InventoryItem item = itemWith(10);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.adjustTo(-1));
    }

    @Test
    void shouldRejectAdjustmentThatChangesNothing() {
        InventoryItem item = itemWith(10);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.adjustTo(10));
    }
}
