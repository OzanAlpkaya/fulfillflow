package com.ozanalpkaya.fulfillflow.inventory.persistence;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventoryItemRepository
        extends JpaRepository<InventoryItem, UUID> {

    Optional<InventoryItem> findByWarehouseIdAndProductVariantId(
            UUID warehouseId,
            UUID productVariantId
    );

    boolean existsByWarehouseIdAndProductVariantId(
            UUID warehouseId,
            UUID productVariantId
    );

    List<InventoryItem> findAllByWarehouseIdOrderByCreatedAtAsc(
            UUID warehouseId
    );

    List<InventoryItem> findAllByProductVariantIdOrderByCreatedAtAsc(
            UUID productVariantId
    );
}
