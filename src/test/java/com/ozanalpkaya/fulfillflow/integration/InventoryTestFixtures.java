package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.product.application.CreateVariantCommand;
import com.ozanalpkaya.fulfillflow.product.application.CreatedProduct;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.warehouse.application.CreateWarehouseCommand;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseService;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Seeds the warehouse and product rows the inventory tests hang off, through the
 * owning modules' application services. Codes and SKUs are unique per call so
 * tests sharing the container do not collide.
 */
@Component
public class InventoryTestFixtures {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final WarehouseService warehouseService;
    private final ProductService productService;

    public InventoryTestFixtures(
            WarehouseService warehouseService,
            ProductService productService
    ) {
        this.warehouseService = warehouseService;
        this.productService = productService;
    }

    public UUID createWarehouse() {
        int sequence = COUNTER.incrementAndGet();

        return warehouseService.create(new CreateWarehouseCommand(
                "WH-TEST-" + sequence,
                "Test Warehouse " + sequence,
                "Antalya"
        )).getId();
    }

    public UUID createProductVariant() {
        int sequence = COUNTER.incrementAndGet();

        CreatedProduct created = productService.create(
                "Test Product " + sequence,
                "Created by an integration test",
                "TestBrand",
                List.of(new CreateVariantCommand(
                        "SKU-TEST-" + sequence,
                        "Default",
                        new BigDecimal("199.90"),
                        "TRY"
                ))
        );

        return created.variants().getFirst().getId();
    }
}
