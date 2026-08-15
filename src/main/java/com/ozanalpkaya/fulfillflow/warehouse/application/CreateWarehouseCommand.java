package com.ozanalpkaya.fulfillflow.warehouse.application;

public record CreateWarehouseCommand(
        String code,
        String name,
        String city
) {
}
