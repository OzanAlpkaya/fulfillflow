package com.ozanalpkaya.fulfillflow.order.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the acceptance criterion "invalid status transitions are rejected" at
 * the level of the lifecycle itself.
 */
class OrderStatusTest {

    @ParameterizedTest
    @CsvSource({
            "CREATED,            INVENTORY_RESERVED",
            "CREATED,            CANCELLED",
            "INVENTORY_RESERVED, CONFIRMED",
            "INVENTORY_RESERVED, PAYMENT_FAILED",
            "INVENTORY_RESERVED, CANCELLED",
            "PAYMENT_FAILED,     CONFIRMED",
            "PAYMENT_FAILED,     CANCELLED",
            "CONFIRMED,          SHIPPED",
            "CONFIRMED,          CANCELLED",
            "SHIPPED,            DELIVERED"
    })
    void shouldAllowTheseTransitions(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "CREATED,            CONFIRMED",
            "CREATED,            SHIPPED",
            "CREATED,            DELIVERED",
            "CREATED,            PAYMENT_FAILED",
            "INVENTORY_RESERVED, SHIPPED",
            "CONFIRMED,          DELIVERED",
            "SHIPPED,            CANCELLED",
            "DELIVERED,          CANCELLED",
            "CANCELLED,          CREATED",
            "CANCELLED,          INVENTORY_RESERVED"
    })
    void shouldRejectTheseTransitions(OrderStatus from, OrderStatus to) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void shouldNeverAllowATransitionToItself(OrderStatus status) {
        assertThat(status.canTransitionTo(status)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(OrderStatus.class)
    void everyStatusShouldHaveTransitionRulesDefined(OrderStatus status) {
        assertThat(status.allowedNextStates()).isNotNull();
    }

    @Test
    void cancelledAndDeliveredShouldBeTerminal() {
        assertThat(OrderStatus.CANCELLED.isTerminal()).isTrue();
        assertThat(OrderStatus.DELIVERED.isTerminal()).isTrue();
    }

    @Test
    void createdShouldNotBeTerminal() {
        assertThat(OrderStatus.CREATED.isTerminal()).isFalse();
    }
}
