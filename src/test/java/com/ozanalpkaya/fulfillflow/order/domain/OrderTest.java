package com.ozanalpkaya.fulfillflow.order.domain;

import com.ozanalpkaya.fulfillflow.order.exception.DuplicateOrderLineException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderQuantityException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderStatusTransitionException;
import com.ozanalpkaya.fulfillflow.order.exception.MixedCurrencyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotModifiableException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class OrderTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    private Order anOrder() {
        return Order.create("ORD-000001", CUSTOMER_ID, "TRY", null, null);
    }

    private void addLine(Order order, String price, int quantity) {
        order.addItem(
                UUID.randomUUID(),
                "SKU-" + quantity + "-" + price,
                "A product",
                new BigDecimal(price),
                "TRY",
                quantity
        );
    }

    // --- creation -----------------------------------------------------------

    @Test
    void shouldStartAsCreatedWithZeroTotal() {
        Order order = anOrder();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("0");
        assertThat(order.getItems()).isEmpty();
        assertThat(order.getCustomerId()).isEqualTo(CUSTOMER_ID);
    }

    @Test
    void shouldNotExposeAModifiableItemList() {
        Order order = anOrder();

        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> order.getItems().clear());
    }

    // --- totals -------------------------------------------------------------

    @Test
    void shouldComputeLineTotalFromPriceAndQuantity() {
        Order order = anOrder();

        addLine(order, "19.99", 3);

        assertThat(order.getItems().getFirst().getLineTotal())
                .isEqualByComparingTo("59.97");
    }

    @Test
    void shouldTotalAllLines() {
        Order order = anOrder();

        addLine(order, "19.99", 3);   // 59.97
        addLine(order, "5.50", 2);    // 11.00
        addLine(order, "100.00", 1);  // 100.00

        assertThat(order.getTotalAmount()).isEqualByComparingTo("170.97");
    }

    @Test
    void shouldKeepTheTotalInStepAsLinesAreAdded() {
        Order order = anOrder();

        addLine(order, "10.00", 1);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("10.00");

        addLine(order, "2.50", 4);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("20.00");
    }

    // --- line rules ---------------------------------------------------------

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -50})
    void shouldRejectNonPositiveQuantity(int quantity) {
        Order order = anOrder();

        assertThatExceptionOfType(InvalidOrderQuantityException.class)
                .isThrownBy(() -> addLine(order, "10.00", quantity));
    }

    @Test
    void shouldRejectTheSameVariantTwice() {
        Order order = anOrder();
        UUID variantId = UUID.randomUUID();

        order.addItem(
                variantId, "SKU-1", "A product",
                new BigDecimal("10.00"), "TRY", 1
        );

        assertThatExceptionOfType(DuplicateOrderLineException.class)
                .isThrownBy(() -> order.addItem(
                        variantId, "SKU-1", "A product",
                        new BigDecimal("10.00"), "TRY", 2
                ));

        assertThat(order.getItems()).hasSize(1);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("10.00");
    }

    @Test
    void shouldRejectALineInAnotherCurrency() {
        Order order = anOrder();

        assertThatExceptionOfType(MixedCurrencyOrderException.class)
                .isThrownBy(() -> order.addItem(
                        UUID.randomUUID(), "SKU-USD", "A product",
                        new BigDecimal("10.00"), "USD", 1
                ));

        assertThat(order.getItems()).isEmpty();
    }

    @Test
    void shouldNotChangeTheTotalWhenALineIsRejected() {
        Order order = anOrder();

        addLine(order, "10.00", 1);

        assertThatExceptionOfType(InvalidOrderQuantityException.class)
                .isThrownBy(() -> addLine(order, "99.00", 0));

        assertThat(order.getTotalAmount()).isEqualByComparingTo("10.00");
        assertThat(order.getItems()).hasSize(1);
    }

    // --- status transitions -------------------------------------------------

    @Test
    void shouldCancelFromCreated() {
        Order order = anOrder();
        addLine(order, "10.00", 1);

        order.cancel("changed my mind");

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getCancelledAt()).isNotNull();
        assertThat(order.getCancellationReason()).isEqualTo("changed my mind");
    }

    @Test
    void shouldRejectCancellingTwice() {
        Order order = anOrder();
        addLine(order, "10.00", 1);
        order.cancel("first");

        assertThatExceptionOfType(InvalidOrderStatusTransitionException.class)
                .isThrownBy(() -> order.cancel("second"))
                .satisfies(exception -> {
                    assertThat(exception.getCurrentStatus())
                            .isEqualTo(OrderStatus.CANCELLED);
                    assertThat(exception.getTargetStatus())
                            .isEqualTo(OrderStatus.CANCELLED);
                });

        assertThat(order.getCancellationReason())
                .as("the first cancellation reason must survive")
                .isEqualTo("first");
    }

    @Test
    void shouldRejectAnIllegalTransition() {
        Order order = anOrder();

        assertThatExceptionOfType(InvalidOrderStatusTransitionException.class)
                .isThrownBy(() -> order.transitionTo(OrderStatus.SHIPPED));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void shouldAllowTheReservationTransitionSprintFourWillUse() {
        Order order = anOrder();
        addLine(order, "10.00", 1);

        order.transitionTo(OrderStatus.INVENTORY_RESERVED);

        assertThat(order.getStatus())
                .isEqualTo(OrderStatus.INVENTORY_RESERVED);
    }

    @Test
    void shouldRefuseNewLinesOnceTheOrderHasLeftCreated() {
        Order order = anOrder();
        addLine(order, "10.00", 1);
        order.transitionTo(OrderStatus.INVENTORY_RESERVED);

        assertThatExceptionOfType(OrderNotModifiableException.class)
                .isThrownBy(() -> addLine(order, "5.00", 1));

        assertThat(order.getItems()).hasSize(1);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("10.00");
    }
}
