package com.ozanalpkaya.fulfillflow.inventory.api;

import com.ozanalpkaya.fulfillflow.inventory.application.CreateInventoryItemCommand;
import com.ozanalpkaya.fulfillflow.inventory.application.InventoryService;
import com.ozanalpkaya.fulfillflow.inventory.application.StockChangeCommand;
import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory-items")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping
    public ResponseEntity<InventoryItemResponse> create(
            @Valid @RequestBody CreateInventoryItemRequest request
    ) {
        CreateInventoryItemCommand command = new CreateInventoryItemCommand(
                request.warehouseId(),
                request.productVariantId(),
                request.initialQuantity()
        );

        InventoryItem item = inventoryService.createItem(command);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(InventoryItemResponse.from(item));
    }

    @GetMapping("/{inventoryItemId}")
    public InventoryItemResponse getById(
            @PathVariable UUID inventoryItemId
    ) {
        return InventoryItemResponse.from(
                inventoryService.getById(inventoryItemId)
        );
    }

    @GetMapping
    public List<InventoryItemResponse> getByWarehouse(
            @RequestParam UUID warehouseId,
            @RequestParam(required = false) UUID productVariantId
    ) {
        if (productVariantId != null) {
            return List.of(
                    InventoryItemResponse.from(
                            inventoryService.getByWarehouseAndVariant(
                                    warehouseId,
                                    productVariantId
                            )
                    )
            );
        }

        return inventoryService.getByWarehouse(warehouseId)
                .stream()
                .map(InventoryItemResponse::from)
                .toList();
    }

    @PostMapping("/{inventoryItemId}/stock-in")
    public InventoryItemResponse stockIn(
            @PathVariable UUID inventoryItemId,
            @Valid @RequestBody StockChangeRequest request
    ) {
        StockChangeCommand command = new StockChangeCommand(
                inventoryItemId,
                request.quantity(),
                request.reference(),
                request.note()
        );

        return InventoryItemResponse.from(
                inventoryService.increaseStock(command)
        );
    }

    @PostMapping("/{inventoryItemId}/stock-out")
    public InventoryItemResponse stockOut(
            @PathVariable UUID inventoryItemId,
            @Valid @RequestBody StockChangeRequest request
    ) {
        StockChangeCommand command = new StockChangeCommand(
                inventoryItemId,
                request.quantity(),
                request.reference(),
                request.note()
        );

        return InventoryItemResponse.from(
                inventoryService.decreaseStock(command)
        );
    }

    @PostMapping("/{inventoryItemId}/adjustment")
    public InventoryItemResponse adjust(
            @PathVariable UUID inventoryItemId,
            @Valid @RequestBody StockAdjustmentRequest request
    ) {
        StockChangeCommand command = new StockChangeCommand(
                inventoryItemId,
                request.availableQuantity(),
                request.reference(),
                request.note()
        );

        return InventoryItemResponse.from(
                inventoryService.adjustStock(command)
        );
    }

    @GetMapping("/{inventoryItemId}/movements")
    public List<InventoryMovementResponse> getMovements(
            @PathVariable UUID inventoryItemId
    ) {
        return inventoryService.getMovements(inventoryItemId)
                .stream()
                .map(InventoryMovementResponse::from)
                .toList();
    }
}
