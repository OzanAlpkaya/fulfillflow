package com.ozanalpkaya.fulfillflow.warehouse.exception;

import java.util.UUID;

public class WarehouseNotFoundException extends RuntimeException {

    public WarehouseNotFoundException(UUID warehouseId) {
        super("Warehouse not found: " + warehouseId);
    }
}
