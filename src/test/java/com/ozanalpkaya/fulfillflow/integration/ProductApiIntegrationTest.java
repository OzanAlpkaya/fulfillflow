package com.ozanalpkaya.fulfillflow.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

class ProductApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private RestTestClient restTestClient;

    @Test
    void shouldCreateProductWithVariants() {
        String requestBody = """
                {
                  "name": "Nike Air Max",
                  "description": "Running shoe",
                  "brand": "Nike",
                  "variants": [
                    {
                      "sku": "NIKE-TEST-BLK-42",
                      "name": "Black / 42",
                      "price": 4999.90,
                      "currency": "try"
                    }
                  ]
                }
                """;

        restTestClient.post()
                .uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Nike Air Max")
                .jsonPath("$.status").isEqualTo("DRAFT")
                .jsonPath("$.variants.length()").isEqualTo(1)
                .jsonPath("$.variants[0].sku")
                .isEqualTo("NIKE-TEST-BLK-42")
                .jsonPath("$.variants[0].currency")
                .isEqualTo("TRY");
    }

    @Test
    void shouldRejectDuplicateSkuInSameRequest() {
        String requestBody = """
                {
                  "name": "Duplicate Product",
                  "brand": "Nike",
                  "variants": [
                    {
                      "sku": "DUPLICATE-SKU",
                      "name": "First",
                      "price": 100.00,
                      "currency": "TRY"
                    },
                    {
                      "sku": "duplicate-sku",
                      "name": "Second",
                      "price": 200.00,
                      "currency": "TRY"
                    }
                  ]
                }
                """;

        restTestClient.post()
                .uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title")
                .isEqualTo("Duplicate SKU in request");
    }

    @Autowired
    private com.ozanalpkaya.fulfillflow.product.persistence.ProductRepository
            productRepository;

    @Test
    void shouldRollbackProductWhenVariantCreationFails() {
        long productCountBefore = productRepository.count();

        String requestBody = """
            {
              "name": "Rollback Product",
              "brand": "Test Brand",
              "variants": [
                {
                  "sku": "ROLLBACK-SKU",
                  "name": "First",
                  "price": 100.00,
                  "currency": "TRY"
                },
                {
                  "sku": "rollback-sku",
                  "name": "Duplicate",
                  "price": 150.00,
                  "currency": "TRY"
                }
              ]
            }
            """;

        restTestClient.post()
                .uri("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .exchange()
                .expectStatus().isBadRequest();

        long productCountAfter = productRepository.count();

        assertThat(productCountAfter)
                .isEqualTo(productCountBefore);
    }
}
