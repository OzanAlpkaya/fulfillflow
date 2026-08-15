package com.ozanalpkaya.fulfillflow.warehouse.application;

import com.ozanalpkaya.fulfillflow.warehouse.domain.Warehouse;

import java.util.UUID;

/**
 * Read model other modules use to check a warehouse without reaching into the
 * warehouse module's repository or entity.
 */
public record WarehouseSummary(
        UUID id,
        String code,
        String name,
        boolean active
) {

    static WarehouseSummary from(Warehouse warehouse) {
        return new WarehouseSummary(
                warehouse.getId(),
                warehouse.getCode(),
                warehouse.getName(),
                warehouse.isActive()
        );
    }
}
