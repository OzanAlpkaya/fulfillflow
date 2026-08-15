package com.ozanalpkaya.fulfillflow.order.application;

import com.ozanalpkaya.fulfillflow.order.domain.Address;

import java.util.List;
import java.util.UUID;

/**
 * @param billingAddress  optional
 * @param shippingAddress optional
 */
public record CreateOrderCommand(
        UUID customerId,
        List<CreateOrderLineCommand> lines,
        Address billingAddress,
        Address shippingAddress
) {
}
