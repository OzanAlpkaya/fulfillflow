package com.ozanalpkaya.fulfillflow.order.application;

import com.ozanalpkaya.fulfillflow.order.domain.Address;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read model other modules use to inspect an order without holding its entity,
 * following the precedent {@code CustomerSummary} and {@code ProductVariantSummary}
 * set in Sprints 1 and 3.
 *
 * <p>Only the countries are carried from the addresses: that is all the payment
 * module's risk heuristic looks at, and there is no reason to hand another
 * module a customer's street address.
 */
public record OrderSummary(
        UUID id,
        String orderNo,
        UUID customerId,
        OrderStatus status,
        String currency,
        BigDecimal totalAmount,
        String billingCountry,
        String shippingCountry
) {

    static OrderSummary from(Order order) {
        return new OrderSummary(
                order.getId(),
                order.getOrderNo(),
                order.getCustomerId(),
                order.getStatus(),
                order.getCurrency(),
                order.getTotalAmount(),
                countryOf(order.getBillingAddress()),
                countryOf(order.getShippingAddress())
        );
    }

    private static String countryOf(Address address) {
        return address == null ? null : address.getCountry();
    }
}
