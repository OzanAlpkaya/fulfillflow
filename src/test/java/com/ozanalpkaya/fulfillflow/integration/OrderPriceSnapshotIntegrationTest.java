package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.order.application.CreateOrderCommand;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers the Sprint 3 rule "once an order is created, its order item prices
 * never change".
 *
 * <p>This is the one rule a unit test cannot really prove: it only means
 * anything once the order has been written to the database, the catalogue has
 * been repriced independently, and the order is then read back fresh.
 */
class OrderPriceSnapshotIntegrationTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;

    @Autowired
    private ProductService productService;

    @Autowired
    private OrderTestFixtures fixtures;

    @Test
    void repricingAVariantMustNotRewriteAnOrderAlreadyPlaced() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("100.00", "TRY");

        Order placed = orderService.create(new CreateOrderCommand(
                customerId,
                List.of(new CreateOrderLineCommand(variantId, 2)),
                null,
                null
        ));

        assertThat(placed.getTotalAmount()).isEqualByComparingTo("200.00");

        // the catalogue price doubles after the order was placed
        fixtures.repriceVariant(variantId, "200.00", "TRY");

        assertThat(productService.findVariantSummaryById(variantId)
                .orElseThrow()
                .price())
                .as("the catalogue really did change")
                .isEqualByComparingTo("200.00");

        Order reloaded = orderService.getById(placed.getId());

        assertThat(reloaded.getItems().getFirst().getUnitPrice())
                .as("the order line keeps the price it was placed at")
                .isEqualByComparingTo("100.00");
        assertThat(reloaded.getItems().getFirst().getLineTotal())
                .isEqualByComparingTo("200.00");
        assertThat(reloaded.getTotalAmount())
                .as("the order total is unaffected by the reprice")
                .isEqualByComparingTo("200.00");
    }

    @Test
    void anOrderPlacedAfterTheRepriceShouldUseTheNewPrice() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("100.00", "TRY");

        Order before = orderService.create(new CreateOrderCommand(
                customerId,
                List.of(new CreateOrderLineCommand(variantId, 1)),
                null,
                null
        ));

        fixtures.repriceVariant(variantId, "150.00", "TRY");

        Order after = orderService.create(new CreateOrderCommand(
                customerId,
                List.of(new CreateOrderLineCommand(variantId, 1)),
                null,
                null
        ));

        assertThat(orderService.getById(before.getId()).getTotalAmount())
                .isEqualByComparingTo("100.00");
        assertThat(orderService.getById(after.getId()).getTotalAmount())
                .isEqualByComparingTo("150.00");
    }
}
