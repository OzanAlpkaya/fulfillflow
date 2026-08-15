package com.ozanalpkaya.fulfillflow.inventory.persistence;

import com.ozanalpkaya.fulfillflow.inventory.domain.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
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

    /**
     * Takes a write lock on every inventory row holding any of these variants,
     * so concurrent reservations serialise instead of racing.
     *
     * <p><strong>Ordered by id on purpose.</strong> A reservation locks several
     * rows in one transaction; if two transactions took those rows in different
     * orders they would deadlock. A single, stable ordering means every
     * transaction queues for them the same way.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT item
            FROM InventoryItem item
            WHERE item.productVariantId IN :productVariantIds
            ORDER BY item.id
            """)
    List<InventoryItem> lockAllByProductVariantIds(
            @Param("productVariantIds") Collection<UUID> productVariantIds
    );

    /**
     * Same stable id ordering as {@link #lockAllByProductVariantIds}, so
     * releasing or confirming a reservation cannot deadlock against one being
     * taken.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT item
            FROM InventoryItem item
            WHERE item.id IN :ids
            ORDER BY item.id
            """)
    List<InventoryItem> lockAllByIds(@Param("ids") Collection<UUID> ids);
}
