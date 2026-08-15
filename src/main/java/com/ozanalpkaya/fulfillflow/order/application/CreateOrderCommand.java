package com.ozanalpkaya.fulfillflow.order.application;

import java.util.List;
import java.util.UUID;

public record CreateOrderCommand(
        UUID customerId,
        List<CreateOrderLineCommand> lines
) {
}
