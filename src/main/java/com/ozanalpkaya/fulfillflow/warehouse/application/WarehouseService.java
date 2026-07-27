package com.ozanalpkaya.fulfillflow.warehouse.application;

import com.ozanalpkaya.fulfillflow.warehouse.domain.Warehouse;
import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseCodeAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.warehouse.persistence.WarehouseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;

    public WarehouseService(WarehouseRepository warehouseRepository) {
        this.warehouseRepository = warehouseRepository;
    }

    @Transactional
    public Warehouse create(CreateWarehouseCommand command) {
        String normalizedCode = command.code()
                .trim()
                .toUpperCase();

        if (warehouseRepository.existsByCode(normalizedCode)) {
            throw new WarehouseCodeAlreadyExistsException(normalizedCode);
        }

        Warehouse warehouse = Warehouse.create(
                normalizedCode,
                command.name().trim(),
                command.city().trim()
        );

        return warehouseRepository.save(warehouse);
    }
}