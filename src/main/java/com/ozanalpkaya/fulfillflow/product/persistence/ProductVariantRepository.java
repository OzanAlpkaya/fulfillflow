package com.ozanalpkaya.fulfillflow.product.persistence;

import com.ozanalpkaya.fulfillflow.product.domain.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductVariantRepository
        extends JpaRepository<ProductVariant, UUID> {

    Optional<ProductVariant> findBySku(String sku);

    boolean existsBySku(String sku);

    List<ProductVariant> findAllBySkuIn(Collection<String> skus);

    List<ProductVariant> findAllByProductIdOrderByCreatedAtAsc(UUID productId);

    boolean existsByProductIdAndActiveTrue(UUID productId);

    Optional<ProductVariant> findByIdAndProductId(
            UUID variantId,
            UUID productId
    );
}
