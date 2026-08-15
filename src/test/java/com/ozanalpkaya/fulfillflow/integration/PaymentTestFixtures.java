package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.order.application.CreateOrderCommand;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.Address;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Builds orders that land in a chosen risk band, so a payment test can say which
 * path it is exercising instead of reverse-engineering a score.
 *
 * <p>The bands come out of the default weights, and every customer these
 * fixtures create is brand new — which is itself one of the signals:
 *
 * <ul>
 *   <li>cheap order → nothing fires → 0.000 → LOW
 *   <li>5,000 order → high amount (0.250) + new customer (0.300) → 0.550 → MEDIUM
 *   <li>the same plus a country mismatch (0.250) → 0.800 → HIGH
 * </ul>
 */
@Component
public class PaymentTestFixtures {

    /** Below the new-customer amount threshold, so no rule fires. */
    public static final String LOW_RISK_PRICE = "100.00";

    /** At the high-amount threshold. */
    public static final String MEDIUM_RISK_PRICE = "5000.00";

    private final OrderService orderService;
    private final OrderTestFixtures orderFixtures;
    private final ReservationTestFixtures reservationFixtures;

    public PaymentTestFixtures(
            OrderService orderService,
            OrderTestFixtures orderFixtures,
            ReservationTestFixtures reservationFixtures
    ) {
        this.orderService = orderService;
        this.orderFixtures = orderFixtures;
        this.reservationFixtures = reservationFixtures;
    }

    /** An order with stock reserved, scoring in the LOW band. */
    public UUID reservedLowRiskOrder() {
        return reserve(order(LOW_RISK_PRICE, "TR", "TR"));
    }

    /** An order with stock reserved, scoring in the MEDIUM (review) band. */
    public UUID reservedMediumRiskOrder() {
        return reserve(order(MEDIUM_RISK_PRICE, "TR", "TR"));
    }

    /** An order with stock reserved, scoring in the HIGH (decline) band. */
    public UUID reservedHighRiskOrder() {
        return reserve(order(MEDIUM_RISK_PRICE, "TR", "DE"));
    }

    /** An order that has not reserved anything yet. */
    public UUID unreservedLowRiskOrder() {
        return order(LOW_RISK_PRICE, "TR", "TR");
    }

    public UUID createCustomer() {
        return orderFixtures.createCustomer();
    }

    /**
     * Another reserved order for an existing customer, so a test can build up
     * the payment history the instrument-level rules read.
     */
    public UUID reservedLowRiskOrderFor(UUID customerId) {
        UUID variantId =
                reservationFixtures.createStockedVariant(LOW_RISK_PRICE, 10);

        return reserve(orderService.create(new CreateOrderCommand(
                customerId,
                List.of(new CreateOrderLineCommand(variantId, 1)),
                address("TR"),
                address("TR")
        )).getId());
    }

    public UUID reserve(UUID orderId) {
        orderService.reserveInventory(orderId);

        return orderId;
    }

    public UUID variantOf(UUID orderId) {
        return orderService.getById(orderId)
                .getItems()
                .getFirst()
                .getProductVariantId();
    }

    private UUID order(
            String unitPrice,
            String billingCountry,
            String shippingCountry
    ) {
        UUID variantId = reservationFixtures.createStockedVariant(unitPrice, 10);

        return orderService.create(new CreateOrderCommand(
                orderFixtures.createCustomer(),
                List.of(new CreateOrderLineCommand(variantId, 1)),
                address(billingCountry),
                address(shippingCountry)
        )).getId();
    }

    private Address address(String country) {
        return new Address("1 Test Street", "Testville", "34000", country);
    }
}
