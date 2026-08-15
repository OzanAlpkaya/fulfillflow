package com.ozanalpkaya.fulfillflow.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "product_variants")
public class ProductVariant {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, unique = true, length = 100)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ProductVariant() {
    }

    public ProductVariant(
            UUID id,
            Product product,
            String sku,
            String name,
            BigDecimal price,
            String currency,
            boolean active,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.product = product;
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.currency = currency;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ProductVariant create(
            Product product,
            String sku,
            String name,
            BigDecimal price,
            String currency
    ) {
        OffsetDateTime now = OffsetDateTime.now();

        return new ProductVariant(
                UUID.randomUUID(),
                product,
                sku,
                name,
                price,
                currency,
                true,
                now,
                now
        );
    }

    public void updateDetails(
            String sku,
            String name,
            BigDecimal price,
            String currency
    ) {
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.currency = currency;
        this.updatedAt = OffsetDateTime.now();
    }

    public void deactivate() {
        if (!this.active) {
            return;
        }

        this.active = false;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getCurrency() {
        return currency;
    }

    public boolean isActive() {
        return active;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
