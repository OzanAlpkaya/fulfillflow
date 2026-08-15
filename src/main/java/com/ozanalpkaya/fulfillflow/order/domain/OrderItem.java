package com.ozanalpkaya.fulfillflow.order.domain;

import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderQuantityException;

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

/**
 * One line of an order.
 *
 * <p>The SKU, product name, unit price and currency are <strong>snapshots taken
 * when the order was placed</strong>. They are never refreshed from the
 * catalogue afterwards — repricing a variant must not rewrite the history of an
 * order that has already been placed.
 *
 * <p>The variant is referenced by id rather than by a JPA association: the order
 * module must not import the product module's entities.
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @Column(name = "product_variant_id", nullable = false)
    private UUID productVariantId;

    @Column(nullable = false, length = 100)
    private String sku;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected OrderItem() {
    }

    public OrderItem(
            UUID id,
            Order order,
            UUID productVariantId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            String currency,
            int quantity,
            BigDecimal lineTotal,
            OffsetDateTime createdAt
    ) {
        this.id = id;
        this.order = order;
        this.productVariantId = productVariantId;
        this.sku = sku;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.currency = currency;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
        this.createdAt = createdAt;
    }

    /**
     * Snapshots the catalogue values onto a new line and derives its total.
     */
    public static OrderItem create(
            Order order,
            UUID productVariantId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            String currency,
            int quantity
    ) {
        if (quantity <= 0) {
            throw new InvalidOrderQuantityException(sku, quantity);
        }

        return new OrderItem(
                UUID.randomUUID(),
                order,
                productVariantId,
                sku,
                productName,
                unitPrice,
                currency,
                quantity,
                unitPrice.multiply(BigDecimal.valueOf(quantity)),
                OffsetDateTime.now()
        );
    }

    public UUID getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public UUID getProductVariantId() {
        return productVariantId;
    }

    public String getSku() {
        return sku;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public String getCurrency() {
        return currency;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
