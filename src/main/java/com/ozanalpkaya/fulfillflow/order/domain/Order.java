package com.ozanalpkaya.fulfillflow.order.domain;

import com.ozanalpkaya.fulfillflow.order.exception.DuplicateOrderLineException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderStatusTransitionException;
import com.ozanalpkaya.fulfillflow.order.exception.MixedCurrencyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotModifiableException;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * An order placed by a customer.
 *
 * <p>{@link OrderItem} is part of this aggregate — lines are only ever created
 * through {@link #addItem}, which is also what keeps {@code totalAmount}
 * correct. The total is never accepted from a caller.
 *
 * <p>The customer is referenced by id rather than by a JPA association: the
 * order module must not import the customer module's entities.
 */
@Entity
@Table(name = "orders")
public class Order {

    @Id
    private UUID id;

    @Column(name = "order_no", nullable = false, unique = true, length = 50)
    private String orderNo;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @OneToMany(
            mappedBy = "order",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<OrderItem> items = new ArrayList<>();

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(
                    name = "line1",
                    column = @Column(name = "billing_line1", length = 200)
            ),
            @AttributeOverride(
                    name = "city",
                    column = @Column(name = "billing_city", length = 100)
            ),
            @AttributeOverride(
                    name = "postalCode",
                    column = @Column(name = "billing_postal_code", length = 20)
            ),
            @AttributeOverride(
                    name = "country",
                    column = @Column(
                            name = "billing_country",
                            length = 2
                    )
            )
    })
    private Address billingAddress;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(
                    name = "line1",
                    column = @Column(name = "shipping_line1", length = 200)
            ),
            @AttributeOverride(
                    name = "city",
                    column = @Column(name = "shipping_city", length = 100)
            ),
            @AttributeOverride(
                    name = "postalCode",
                    column = @Column(name = "shipping_postal_code", length = 20)
            ),
            @AttributeOverride(
                    name = "country",
                    column = @Column(
                            name = "shipping_country",
                            length = 2
                    )
            )
    })
    private Address shippingAddress;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected Order() {
    }

    public Order(
            UUID id,
            String orderNo,
            UUID customerId,
            OrderStatus status,
            String currency,
            BigDecimal totalAmount,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        this.id = id;
        this.orderNo = orderNo;
        this.customerId = customerId;
        this.status = status;
        this.currency = currency;
        this.totalAmount = totalAmount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * @param billingAddress  optional; the risk heuristic in Sprint 5 compares
     *                        its country against the shipping one
     * @param shippingAddress optional, for the same reason
     */
    public static Order create(
            String orderNo,
            UUID customerId,
            String currency,
            Address billingAddress,
            Address shippingAddress
    ) {
        OffsetDateTime now = OffsetDateTime.now();

        Order order = new Order(
                UUID.randomUUID(),
                orderNo,
                customerId,
                OrderStatus.CREATED,
                currency,
                BigDecimal.ZERO,
                now,
                now
        );

        order.billingAddress = billingAddress;
        order.shippingAddress = shippingAddress;

        return order;
    }

    /**
     * Adds a line from a catalogue snapshot and recomputes the order total.
     *
     * @throws OrderNotModifiableException  once the order has left CREATED
     * @throws MixedCurrencyOrderException  if the line's currency differs
     * @throws DuplicateOrderLineException  if the variant is already on the order
     */
    public OrderItem addItem(
            UUID productVariantId,
            String sku,
            String productName,
            BigDecimal unitPrice,
            String currency,
            int quantity
    ) {
        if (this.status != OrderStatus.CREATED) {
            throw new OrderNotModifiableException(this.id, this.status);
        }

        if (!this.currency.equals(currency)) {
            throw new MixedCurrencyOrderException(
                    this.currency,
                    currency,
                    sku
            );
        }

        boolean alreadyOnOrder = this.items.stream()
                .anyMatch(item ->
                        item.getProductVariantId().equals(productVariantId)
                );

        if (alreadyOnOrder) {
            throw new DuplicateOrderLineException(productVariantId, sku);
        }

        OrderItem item = OrderItem.create(
                this,
                productVariantId,
                sku,
                productName,
                unitPrice,
                currency,
                quantity
        );

        this.items.add(item);
        recalculateTotal();

        return item;
    }

    /**
     * Moves the order to {@code target}, refusing any transition the lifecycle
     * does not allow.
     */
    public void transitionTo(OrderStatus target) {
        if (!this.status.canTransitionTo(target)) {
            throw new InvalidOrderStatusTransitionException(
                    this.id,
                    this.status,
                    target
            );
        }

        this.status = target;
        this.updatedAt = OffsetDateTime.now();
    }

    public void cancel(String reason) {
        transitionTo(OrderStatus.CANCELLED);

        this.cancelledAt = OffsetDateTime.now();
        this.cancellationReason = reason;
    }

    private void recalculateTotal() {
        this.totalAmount = this.items.stream()
                .map(OrderItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public List<OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public Address getBillingAddress() {
        return billingAddress;
    }

    public Address getShippingAddress() {
        return shippingAddress;
    }

    public OffsetDateTime getCancelledAt() {
        return cancelledAt;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public long getVersion() {
        return version;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
