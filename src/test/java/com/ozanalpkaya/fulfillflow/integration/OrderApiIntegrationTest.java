package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.order.api.OrderResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OrderApiIntegrationTest extends IntegrationTestBase {

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private OrderTestFixtures fixtures;

    // --- helpers ------------------------------------------------------------

    private String orderBody(UUID customerId, String linesJson) {
        return """
                {
                  "customerId": "%s",
                  "lines": [%s]
                }
                """.formatted(customerId, linesJson);
    }

    private String line(UUID variantId, int quantity) {
        return """
                {"productVariantId": "%s", "quantity": %d}
                """.formatted(variantId, quantity);
    }

    private OrderResponse createOrder(UUID customerId, String linesJson) {
        return restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, linesJson))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(OrderResponse.class)
                .returnResult()
                .getResponseBody();
    }

    // --- creation -----------------------------------------------------------

    @Test
    void shouldCreateAnOrderAndComputeTheTotal() {
        UUID customerId = fixtures.createCustomer();
        UUID variantA = fixtures.createActiveVariant("19.99", "TRY");
        UUID variantB = fixtures.createActiveVariant("5.50", "TRY");

        OrderResponse order = createOrder(
                customerId,
                line(variantA, 3) + "," + line(variantB, 2)
        );

        assertThat(order).isNotNull();
        assertThat(order.orderNo()).startsWith("ORD-");
        assertThat(order.status().name()).isEqualTo("CREATED");
        assertThat(order.currency()).isEqualTo("TRY");
        assertThat(order.items()).hasSize(2);
        assertThat(order.totalAmount()).isEqualByComparingTo("70.97");
        assertThat(order.cancelledAt()).isNull();
    }

    @Test
    void shouldReturnTheItemSnapshotOnTheDetailResponse() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("12.34", "TRY");

        OrderResponse created = createOrder(customerId, line(variantId, 2));

        restTestClient.get()
                .uri("/api/orders/{id}", created.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.items.length()").isEqualTo(1)
                .jsonPath("$.items[0].productVariantId")
                .isEqualTo(variantId.toString())
                .jsonPath("$.items[0].sku").isNotEmpty()
                .jsonPath("$.items[0].productName").isNotEmpty()
                .jsonPath("$.items[0].unitPrice").isEqualTo(12.34)
                .jsonPath("$.items[0].currency").isEqualTo("TRY")
                .jsonPath("$.items[0].quantity").isEqualTo(2)
                .jsonPath("$.items[0].lineTotal").isEqualTo(24.68);
    }

    @Test
    void shouldIgnoreAnyTotalTheClientTriesToSend() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "customerId": "%s",
                          "totalAmount": 0.01,
                          "lines": [
                            {
                              "productVariantId": "%s",
                              "quantity": 2,
                              "unitPrice": 0.01
                            }
                          ]
                        }
                        """.formatted(customerId, variantId))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.totalAmount").isEqualTo(20.00)
                .jsonPath("$.items[0].unitPrice").isEqualTo(10.00);
    }

    // --- validation ---------------------------------------------------------

    @Test
    void shouldRejectAnOrderWithNoLines() {
        UUID customerId = fixtures.createCustomer();

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, ""))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Validation failed");
    }

    @Test
    void shouldRejectAnUnknownCustomer() {
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(UUID.randomUUID(), line(variantId, 1)))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Customer not found");
    }

    @Test
    void shouldRejectAnInactiveCustomer() {
        UUID customerId = fixtures.createInactiveCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, line(variantId, 1)))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Inactive customer");
    }

    @Test
    void shouldRejectAnUnknownProductVariant() {
        UUID customerId = fixtures.createCustomer();

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, line(UUID.randomUUID(), 1)))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Product variant not found");
    }

    @Test
    void shouldRejectAVariantWhoseProductIsStillDraft() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createVariantOfDraftProduct("10.00");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, line(variantId, 1)))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Inactive product variant");
    }

    @Test
    void shouldRejectANonPositiveQuantity() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(customerId, line(variantId, 0)))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Validation failed");
    }

    @Test
    void shouldRejectTheSameVariantTwice() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(
                        customerId,
                        line(variantId, 1) + "," + line(variantId, 2)
                ))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Duplicate order line");
    }

    @Test
    void shouldRejectLinesInDifferentCurrencies() {
        UUID customerId = fixtures.createCustomer();
        UUID tryVariant = fixtures.createActiveVariant("10.00", "TRY");
        UUID usdVariant = fixtures.createActiveVariant("20.00", "USD");

        restTestClient.post()
                .uri("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .body(orderBody(
                        customerId,
                        line(tryVariant, 1) + "," + line(usdVariant, 1)
                ))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Mixed currency order");
    }

    // --- adding lines to an existing order ----------------------------------

    @Test
    void shouldAddAProductToAnExistingOrderAndRetotal() {
        UUID customerId = fixtures.createCustomer();
        UUID variantA = fixtures.createActiveVariant("10.00", "TRY");
        UUID variantB = fixtures.createActiveVariant("2.50", "TRY");

        OrderResponse order = createOrder(customerId, line(variantA, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/items", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(variantB, 4))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.items.length()").isEqualTo(2)
                .jsonPath("$.totalAmount").isEqualTo(20.00);
    }

    @Test
    void shouldSnapshotThePriceOfALineAddedLater() {
        UUID customerId = fixtures.createCustomer();
        UUID variantA = fixtures.createActiveVariant("10.00", "TRY");
        UUID variantB = fixtures.createActiveVariant("30.00", "TRY");

        OrderResponse order = createOrder(customerId, line(variantA, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/items", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(variantB, 1))
                .exchange()
                .expectStatus().isOk();

        fixtures.repriceVariant(variantB, "99.00", "TRY");

        restTestClient.get()
                .uri("/api/orders/{id}", order.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalAmount").isEqualTo(40.00);
    }

    @Test
    void shouldRejectAddingAVariantAlreadyOnTheOrder() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        OrderResponse order = createOrder(customerId, line(variantId, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/items", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(variantId, 1))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Duplicate order line");
    }

    @Test
    void shouldRejectAddingALineToACancelledOrder() {
        UUID customerId = fixtures.createCustomer();
        UUID variantA = fixtures.createActiveVariant("10.00", "TRY");
        UUID variantB = fixtures.createActiveVariant("5.00", "TRY");

        OrderResponse order = createOrder(customerId, line(variantA, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/cancel", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "no longer wanted"}
                        """)
                .exchange()
                .expectStatus().isOk();

        restTestClient.post()
                .uri("/api/orders/{id}/items", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(variantB, 1))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not modifiable");
    }

    @Test
    void shouldRejectAddingALineInAnotherCurrency() {
        UUID customerId = fixtures.createCustomer();
        UUID tryVariant = fixtures.createActiveVariant("10.00", "TRY");
        UUID usdVariant = fixtures.createActiveVariant("20.00", "USD");

        OrderResponse order = createOrder(customerId, line(tryVariant, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/items", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(usdVariant, 1))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Mixed currency order");
    }

    @Test
    void shouldReturnNotFoundWhenAddingToAnUnknownOrder() {
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        restTestClient.post()
                .uri("/api/orders/{id}/items", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body(line(variantId, 1))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not found");
    }

    // --- cancel -------------------------------------------------------------

    @Test
    void shouldCancelAnOrder() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        OrderResponse order = createOrder(customerId, line(variantId, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/cancel", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "customer changed their mind"}
                        """)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("CANCELLED")
                .jsonPath("$.cancelledAt").isNotEmpty()
                .jsonPath("$.cancellationReason")
                .isEqualTo("customer changed their mind");
    }

    @Test
    void shouldRejectCancellingAnOrderTwice() {
        UUID customerId = fixtures.createCustomer();
        UUID variantId = fixtures.createActiveVariant("10.00", "TRY");

        OrderResponse order = createOrder(customerId, line(variantId, 1));

        restTestClient.post()
                .uri("/api/orders/{id}/cancel", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "first"}
                        """)
                .exchange()
                .expectStatus().isOk();

        restTestClient.post()
                .uri("/api/orders/{id}/cancel", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "second"}
                        """)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.title")
                .isEqualTo("Invalid order status transition")
                .jsonPath("$.currentStatus").isEqualTo("CANCELLED")
                .jsonPath("$.targetStatus").isEqualTo("CANCELLED");
    }

    @Test
    void shouldReturnNotFoundWhenCancellingAnUnknownOrder() {
        restTestClient.post()
                .uri("/api/orders/{id}/cancel", UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"reason": "nope"}
                        """)
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not found");
    }

    // --- queries ------------------------------------------------------------

    @Test
    void shouldListACustomersOrdersNewestFirst() {
        UUID customerId = fixtures.createCustomer();
        UUID variantA = fixtures.createActiveVariant("10.00", "TRY");
        UUID variantB = fixtures.createActiveVariant("20.00", "TRY");

        createOrder(customerId, line(variantA, 1));
        createOrder(customerId, line(variantB, 1));

        restTestClient.get()
                .uri(builder -> builder
                        .path("/api/orders")
                        .queryParam("customerId", customerId)
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.content.length()").isEqualTo(2)
                .jsonPath("$.totalElements").isEqualTo(2)
                .jsonPath("$.page").isEqualTo(0)
                .jsonPath("$.first").isEqualTo(true)
                .jsonPath("$.last").isEqualTo(true)
                .jsonPath("$.content[0].totalAmount").isEqualTo(20.00);
    }

    @Test
    void shouldReturnNotFoundForAnUnknownOrder() {
        restTestClient.get()
                .uri("/api/orders/{id}", UUID.randomUUID())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Order not found");
    }

    @Test
    void shouldReturnNotFoundWhenListingOrdersForAnUnknownCustomer() {
        restTestClient.get()
                .uri(builder -> builder
                        .path("/api/orders")
                        .queryParam("customerId", UUID.randomUUID())
                        .build())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.title").isEqualTo("Customer not found");
    }
}
