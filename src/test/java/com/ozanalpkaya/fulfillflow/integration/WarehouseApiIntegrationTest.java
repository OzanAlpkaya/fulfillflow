package com.ozanalpkaya.fulfillflow.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

class WarehouseApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void shouldCreateWarehouse() {
        String requestBody = """
                {
                  "code": " ant-01 ",
                  "name": " Antalya Main Warehouse ",
                  "city": " Antalya "
                }
                """;

        restTestClient.post()
                .uri("/api/warehouses")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNotEmpty()
                .jsonPath("$.code").isEqualTo("ANT-01")
                .jsonPath("$.name").isEqualTo("Antalya Main Warehouse")
                .jsonPath("$.city").isEqualTo("Antalya")
                .jsonPath("$.active").isEqualTo(true)
                .jsonPath("$.createdAt").isNotEmpty()
                .jsonPath("$.updatedAt").isNotEmpty();
    }
}
