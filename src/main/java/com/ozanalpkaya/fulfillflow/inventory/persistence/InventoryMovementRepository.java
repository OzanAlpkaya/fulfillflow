package com.ozanalpkaya.fulfillflow.inventory.persistence;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryMovementRepository
        extends JpaRepository<InventoryMovement, UUID> {

    List<InventoryMovement> findAllByInventoryItemIdOrderByCreatedAtDesc(
            UUID inventoryItemId
    );

    long countByInventoryItemId(UUID inventoryItemId);
}
