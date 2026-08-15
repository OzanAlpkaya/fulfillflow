package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.api.InventoryItemResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InventoryApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private InventoryTestFixtures fixtures;

    // --- helpers ------------------------------------------------------------

    private InventoryItemResponse createItem(int initialQuantity) {
        return createItem(
                fixtures.createWarehouse(),
                fixtures.createProductVariant(),
                initialQuantity
        );
    }

    private InventoryItemResponse createItem(
            UUID warehouseId,
            UUID productVariantId,
            int initialQuantity
    ) {
        return restTestClient.post()
                .uri("/api/inventory-items")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "warehouseId": "%s",
                          "productVariantId": "%s",
                          "initialQuantity": %d
                        }
                        """.formatted(
                        warehouseId,
                        productVariantId,
                        initialQuantity
                ))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(InventoryItemResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private String stockBody(int quantity) {
        return """
                {
                  "quantity": %d,
                  "reference": "TEST-REF",
                  "note": "integration test"
                }
                """.formatted(quantity);
    }

    // --- creation -----------------------------------------------------------

    @Test
    void shouldCreateInventoryItemWithOpeningStock() {
        UUID warehouseId = fixtures.createWarehouse();
        UUID variantId = fixtures.createProductVariant();

        InventoryItemResponse item = createItem(warehouseId, variantId, 40);

        assertThat(item).isNotNull();
        assertThat(item.warehouseId()).isEqualTo(warehouseId);
        assertThat(item.productVariantId()).isEqualTo(variantId);
        assertThat(item.availableQuantity()).isEqualTo(40);
        assertThat(item.reservedQuantity()).isZero();

        restTestClient.get()
                .uri("/api/inventory-items/{id}/movements", item.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].movementType").isEqualTo("STOCK_IN")
                .jsonPath("$[0].quantity").isEqualTo(40)
                .jsonPath("$[0].availableQuantityAfter").isEqualTo(40);
    }

    @Test
    void shouldRejectDuplicateInventoryItemForSameWarehouseAndVariant() {
        UUID warehouseId = fixtures.createWarehouse();
        UUID variantId = fixtures.createProductVariant();

        createItem(warehouseId, variantId, 10);

        restTestClient.post()
                .uri("/api/inventory-items")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "warehouseId": "%s",
                          "productVariantId": "%s",
                          "initialQuantity": 5
                        }
                        """.formatted(warehouseId, variantId))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Inventory item already exists");
    }

    @Test
    void shouldRejectAnUnknownWarehouse() {
        restTestClient.post()
                .uri("/api/inventory-items")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "warehouseId": "%s",
                          "productVariantId": "%s",
                          "initialQuantity": 5
                        }
                        """.formatted(
                        UUID.randomUUID(),
                        fixtures.createProductVariant()
                ))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Warehouse not found");
    }

    @Test
    void shouldRejectAnUnknownProductVariant() {
        restTestClient.post()
                .uri("/api/inventory-items")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "warehouseId": "%s",
                          "productVariantId": "%s",
                          "initialQuantity": 5
                        }
                        """.formatted(
                        fixtures.createWarehouse(),
                        UUID.randomUUID()
                ))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Product variant not found");
    }

    // --- stock changes ------------------------------------------------------

    @Test
    void shouldIncreaseStock() {
        InventoryItemResponse item = createItem(10);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-in", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(15))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.availableQuantity").isEqualTo(25);
    }

    @Test
    void shouldDecreaseStock() {
        InventoryItemResponse item = createItem(10);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-out", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(4))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.availableQuantity").isEqualTo(6);
    }

    @Test
    void shouldNeverLetStockGoBelowZero() {
        InventoryItemResponse item = createItem(3);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-out", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(4))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Insufficient stock")
                .jsonPath("$.availableQuantity").isEqualTo(3)
                .jsonPath("$.requestedQuantity").isEqualTo(4);

        restTestClient.get()
                .uri("/api/inventory-items/{id}", item.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.availableQuantity")
                .isEqualTo(3);
    }

    @Test
    void shouldAdjustStockToAnAbsoluteQuantity() {
        InventoryItemResponse item = createItem(10);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/adjustment", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "availableQuantity": 7,
                          "note": "stock count"
                        }
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.availableQuantity").isEqualTo(7);

        restTestClient.get()
                .uri("/api/inventory-items/{id}/movements", item.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].movementType").isEqualTo("ADJUSTMENT")
                .jsonPath("$[0].quantity").isEqualTo(3)
                .jsonPath("$[0].availableQuantityAfter").isEqualTo(7);
    }

    @Test
    void shouldRecordAMovementForEveryStockChange() {
        InventoryItemResponse item = createItem(100);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-in", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(50))
                .exchange()
                .expectStatus().isOk();

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-out", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(20))
                .exchange()
                .expectStatus().isOk();

        restTestClient.get()
                .uri("/api/inventory-items/{id}/movements", item.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                // opening stock, stock-in and stock-out are all recorded
                .jsonPath("$.length()").isEqualTo(3);

        restTestClient.get()
                .uri("/api/inventory-items/{id}", item.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.availableQuantity").isEqualTo(130);
    }

    @Test
    void shouldRejectANonPositiveStockChange() {
        InventoryItemResponse item = createItem(10);

        restTestClient.post()
                .uri("/api/inventory-items/{id}/stock-in", item.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(stockBody(0))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Validation failed");
    }

    // --- queries ------------------------------------------------------------

    @Test
    void shouldQueryStockByWarehouseAndVariant() {
        UUID warehouseId = fixtures.createWarehouse();
        UUID variantId = fixtures.createProductVariant();

        createItem(warehouseId, variantId, 12);

        restTestClient.get()
                .uri(builder -> builder
                        .path("/api/inventory-items")
                        .queryParam("warehouseId", warehouseId)
                        .queryParam("productVariantId", variantId)
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].availableQuantity").isEqualTo(12);
    }

    @Test
    void shouldListAllStockInAWarehouse() {
        UUID warehouseId = fixtures.createWarehouse();

        createItem(warehouseId, fixtures.createProductVariant(), 5);
        createItem(warehouseId, fixtures.createProductVariant(), 8);

        restTestClient.get()
                .uri(builder -> builder
                        .path("/api/inventory-items")
                        .queryParam("warehouseId", warehouseId)
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2);
    }

    @Test
    void shouldReturnNotFoundForAnUnknownInventoryItem() {
        restTestClient.get()
                .uri("/api/inventory-items/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Inventory item not found");
    }
}
