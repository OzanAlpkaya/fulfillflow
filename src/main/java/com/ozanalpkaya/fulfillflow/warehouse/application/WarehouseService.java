package com.ozanalpkaya.fulfillflow.warehouse.application;

import com.ozanalpkaya.fulfillflow.warehouse.domain.Warehouse;
import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseCodeAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.warehouse.persistence.WarehouseRepository;
import com.ozanalpkaya.fulfillflow.warehouse.api.CreateWarehouseRequest;
import com.ozanalpkaya.fulfillflow.warehouse.api.WarehouseResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;

    public WarehouseService(WarehouseRepository warehouseRepository) {
        this.warehouseRepository = warehouseRepository;
    }

    @Transactional
    public WarehouseResponse create(CreateWarehouseRequest request) {
        String normalizedCode = request.code().trim().toUpperCase();

        if (warehouseRepository.existsByCode(normalizedCode)) {
            throw new WarehouseCodeAlreadyExistsException(normalizedCode);
        }

        Warehouse warehouse = Warehouse.create(
                normalizedCode,
                request.name().trim(),
                request.city().trim()
        );

        Warehouse savedWarehouse = warehouseRepository.save(warehouse);

        return WarehouseResponse.from(savedWarehouse);
    }
}