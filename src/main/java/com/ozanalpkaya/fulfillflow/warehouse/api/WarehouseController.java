package com.ozanalpkaya.fulfillflow.warehouse.api;

import com.ozanalpkaya.fulfillflow.warehouse.application.CreateWarehouseCommand;
import com.ozanalpkaya.fulfillflow.warehouse.application.WarehouseService;
import com.ozanalpkaya.fulfillflow.warehouse.domain.Warehouse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(WarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @PostMapping
    public ResponseEntity<WarehouseResponse> create(
            @Valid @RequestBody CreateWarehouseRequest request
    ) {
        CreateWarehouseCommand command = new CreateWarehouseCommand(
                request.code(),
                request.name(),
                request.city()
        );

        Warehouse warehouse = warehouseService.create(command);
        WarehouseResponse response = WarehouseResponse.from(warehouse);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
