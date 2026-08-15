package com.ozanalpkaya.fulfillflow.integration;

import com.ozanalpkaya.fulfillflow.inventory.application.CreateInventoryItemCommand;
import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderCommand;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Builds the customer / variant / warehouse / stock / order chain the
 * reservation tests need, through the owning modules' application services.
 */
@Component
public class ReservationTestFixtures {

    private final InventoryService inventoryService;
    private final OrderService orderService;
    private final OrderTestFixtures orderFixtures;
    private final InventoryTestFixtures inventoryFixtures;

    public ReservationTestFixtures(
            InventoryService inventoryService,
            OrderService orderService,
            OrderTestFixtures orderFixtures,
            InventoryTestFixtures inventoryFixtures
    ) {
        this.inventoryService = inventoryService;
        this.orderService = orderService;
        this.orderFixtures = orderFixtures;
        this.inventoryFixtures = inventoryFixtures;
    }

    /** A variant of an ACTIVE product, stocked with {@code quantity} units. */
    public UUID createStockedVariant(String price, int quantity) {
        UUID variantId = orderFixtures.createActiveVariant(price, "TRY");

        stockIn(variantId, quantity);

        return variantId;
    }

    /** Adds another warehouse holding {@code quantity} of an existing variant. */
    public UUID stockIn(UUID variantId, int quantity) {
        UUID warehouseId = inventoryFixtures.createWarehouse();

        inventoryService.createItem(new CreateInventoryItemCommand(
                warehouseId,
                variantId,
                quantity
        ));

        return warehouseId;
    }

    public UUID createOrderFor(UUID variantId, int quantity) {
        return createOrderFor(
                orderFixtures.createCustomer(),
                variantId,
                quantity
        );
    }

    public UUID createOrderFor(
            UUID customerId,
            UUID variantId,
            int quantity
    ) {
        return orderService.create(new CreateOrderCommand(
                customerId,
                List.of(new CreateOrderLineCommand(variantId, quantity)),
                null,
                null
        )).getId();
    }

    public UUID createOrderFor(
            UUID customerId,
            List<CreateOrderLineCommand> lines
    ) {
        return orderService.create(
                new CreateOrderCommand(customerId, lines, null, null)
        ).getId();
    }

    public UUID createCustomer() {
        return orderFixtures.createCustomer();
    }
}
