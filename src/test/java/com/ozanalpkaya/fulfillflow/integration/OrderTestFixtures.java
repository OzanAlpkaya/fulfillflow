package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.customer.application.CustomerService;
import com.ozanalpkaya.fulfillflow.product.application.CreateVariantCommand;
import com.ozanalpkaya.fulfillflow.product.application.CreatedProduct;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Seeds the customers and catalogue rows the order tests hang off, through the
 * owning modules' application services. A product is activated by default, since
 * an order can only contain variants of an ACTIVE product.
 */
@Component
public class OrderTestFixtures {

    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final CustomerService customerService;
    private final ProductService productService;

    public OrderTestFixtures(
            CustomerService customerService,
            ProductService productService
    ) {
        this.customerService = customerService;
        this.productService = productService;
    }

    public UUID createCustomer() {
        int sequence = COUNTER.incrementAndGet();

        return customerService.create(
                "Test",
                "Buyer " + sequence,
                "buyer%d@example.com".formatted(sequence),
                null
        ).getId();
    }

    public UUID createInactiveCustomer() {
        UUID customerId = createCustomer();
        customerService.deactivate(customerId);

        return customerId;
    }

    /**
     * @return the id of the single variant of a newly activated product
     */
    public UUID createActiveVariant(String price, String currency) {
        return createProductWithVariant(price, currency, true);
    }

    public UUID createVariantOfDraftProduct(String price) {
        return createProductWithVariant(price, "TRY", false);
    }

    private UUID createProductWithVariant(
            String price,
            String currency,
            boolean activateProduct
    ) {
        int sequence = COUNTER.incrementAndGet();

        CreatedProduct created = productService.create(
                "Order Test Product " + sequence,
                "Created by an integration test",
                "TestBrand",
                List.of(new CreateVariantCommand(
                        "SKU-ORD-" + sequence,
                        "Default",
                        new BigDecimal(price),
                        currency
                ))
        );

        if (activateProduct) {
            productService.activate(created.product().getId());
        }

        return created.variants().getFirst().getId();
    }

    public UUID productIdOfVariant(UUID variantId) {
        return productService.findVariantSummaryById(variantId)
                .orElseThrow()
                .productId();
    }

    public void repriceVariant(
            UUID variantId,
            String newPrice,
            String currency
    ) {
        UUID productId = productIdOfVariant(variantId);

        productService.updateVariant(
                productId,
                variantId,
                new CreateVariantCommand(
                        productService.findVariantSummaryById(variantId)
                                .orElseThrow()
                                .sku(),
                        "Default",
                        new BigDecimal(newPrice),
                        currency
                )
        );
    }
}
