package com.ozanalpkaya.fulfillflow.product.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "products")
public class Product {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(length = 100)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Product() {
    }

    public Product(
            UUID id,
            String name,
            String description,
            String brand,
            ProductStatus status,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.brand = brand;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Product create(
            String name,
            String description,
            String brand
    ) {
        OffsetDateTime now = OffsetDateTime.now();

        return new Product(
                UUID.randomUUID(),
                name,
                description,
                brand,
                ProductStatus.DRAFT,
                now,
                now
        );
    }

    public void updateDetails(
            String name,
            String description,
            String brand
    ) {
        this.name = name;
        this.description = description;
        this.brand = brand;
        this.updatedAt = OffsetDateTime.now();
    }

    public void activate() {
        if (this.status == ProductStatus.ACTIVE) {
            return;
        }

        this.status = ProductStatus.ACTIVE;
        this.updatedAt = OffsetDateTime.now();
    }

    public void deactivate() {
        if (this.status == ProductStatus.DEACTIVATED) {
            return;
        }

        this.status = ProductStatus.DEACTIVATED;
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getBrand() {
        return brand;
    }

    public ProductStatus getStatus() { return status; }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
