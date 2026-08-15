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

    // --- reservation (Sprint 4) ---------------------------------------------

    @Test
    void shouldMoveStockFromAvailableToReserved() {
        InventoryItem item = itemWith(10);

        item.reserve(4);

        assertThat(item.getAvailableQuantity()).isEqualTo(6);
        assertThat(item.getReservedQuantity()).isEqualTo(4);
    }

    @Test
    void reservingShouldNotChangeTheTotalHeld() {
        InventoryItem item = itemWith(10);

        item.reserve(4);

        assertThat(item.getAvailableQuantity() + item.getReservedQuantity())
                .as("reserving moves stock, it does not create or destroy it")
                .isEqualTo(10);
    }

    @Test
    void shouldRejectReservingMoreThanIsAvailable() {
        InventoryItem item = itemWith(3);

        assertThatExceptionOfType(InsufficientStockException.class)
                .isThrownBy(() -> item.reserve(4));

        assertThat(item.getAvailableQuantity()).isEqualTo(3);
        assertThat(item.getReservedQuantity()).isZero();
    }

    @Test
    void shouldNotReserveAgainstStockAlreadyReserved() {
        InventoryItem item = itemWith(10);

        item.reserve(10);

        assertThatExceptionOfType(InsufficientStockException.class)
                .as("reserved units are spoken for and cannot be reserved twice")
                .isThrownBy(() -> item.reserve(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectNonPositiveReserveQuantity(int quantity) {
        InventoryItem item = itemWith(10);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.reserve(quantity));
    }

    @Test
    void shouldReturnReleasedStockToTheAvailablePool() {
        InventoryItem item = itemWith(10);
        item.reserve(4);

        item.releaseReservation(4);

        assertThat(item.getAvailableQuantity()).isEqualTo(10);
        assertThat(item.getReservedQuantity()).isZero();
    }

    @Test
    void shouldRejectReleasingMoreThanIsReserved() {
        InventoryItem item = itemWith(10);
        item.reserve(2);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.releaseReservation(3));

        assertThat(item.getReservedQuantity()).isEqualTo(2);
        assertThat(item.getAvailableQuantity()).isEqualTo(8);
    }

    @Test
    void confirmingShouldConsumeStockRatherThanReturnIt() {
        InventoryItem item = itemWith(10);
        item.reserve(4);

        item.confirmReservation(4);

        assertThat(item.getReservedQuantity()).isZero();
        assertThat(item.getAvailableQuantity())
                .as("confirmed stock has left the warehouse")
                .isEqualTo(6);
    }

    @Test
    void shouldRejectConfirmingMoreThanIsReserved() {
        InventoryItem item = itemWith(10);
        item.reserve(2);

        assertThatExceptionOfType(InvalidStockQuantityException.class)
                .isThrownBy(() -> item.confirmReservation(3));
    }

    @Test
    void stockOutShouldNotConsumeReservedUnits() {
        InventoryItem item = itemWith(10);
        item.reserve(8);

        assertThatExceptionOfType(InsufficientStockException.class)
                .as("only the 2 unreserved units may be taken out")
                .isThrownBy(() -> item.decreaseStock(3));

        assertThat(item.getReservedQuantity()).isEqualTo(8);
    }
}
