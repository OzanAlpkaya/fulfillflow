package com.ozanalpkaya.fulfillflow.inventory.application;

import java.util.List;
import java.util.UUID;

public record ReserveStockCommand(
        UUID orderId,
        List<ReserveStockLine> lines
) {
}
