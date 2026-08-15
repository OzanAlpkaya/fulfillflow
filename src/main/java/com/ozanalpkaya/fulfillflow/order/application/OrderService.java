package com.ozanalpkaya.fulfillflow.order.application;

import com.ozanalpkaya.fulfillflow.customer.application.CustomerSummary;
import com.ozanalpkaya.fulfillflow.customer.application.CustomerService;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.inventory.application.ReserveStockCommand;
import com.ozanalpkaya.fulfillflow.inventory.application.ReserveStockLine;
import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.NoInventoryForVariantException;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;
import com.ozanalpkaya.fulfillflow.order.exception.EmptyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderStatusTransitionException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveCustomerException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveProductVariantException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotFoundException;
import com.ozanalpkaya.fulfillflow.order.persistence.OrderRepository;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.product.application.ProductVariantSummary;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public entry point for the order module.
 *
 * <p>Customers and product variants are checked through the owning modules'
 * application services — this module never touches their repositories.
 *
 * <p>Stock is deliberately not consulted here. An order is an intent to buy;
 * Sprint 4's reservation workflow is what checks availability and can fail.
 */
@Service
public class OrderService {

    private static final String ORDER_NUMBER_PREFIX = "ORD-";

    private final OrderRepository orderRepository;
    private final CustomerService customerService;
    private final ProductService productService;
    private final ReservationService reservationService;
    private final OrderStateWriter orderStateWriter;

    public OrderService(
            OrderRepository orderRepository,
            CustomerService customerService,
            ProductService productService,
            ReservationService reservationService,
            OrderStateWriter orderStateWriter
    ) {
        this.orderRepository = orderRepository;
        this.customerService = customerService;
        this.productService = productService;
        this.reservationService = reservationService;
        this.orderStateWriter = orderStateWriter;
    }

    @Transactional
    public Order create(CreateOrderCommand command) {
        if (command.lines() == null || command.lines().isEmpty()) {
            throw new EmptyOrderException();
        }

        CustomerSummary customer = requireOrderingCustomer(command.customerId());

        List<ProductVariantSummary> variants =
                resolveOrderableVariants(command.lines());

        // Every line shares the order's currency; addItem rejects any that
        // does not, so a mixed-currency order can never be totalled.
        Order order = Order.create(
                nextOrderNo(),
                customer.id(),
                variants.getFirst().currency(),
                command.billingAddress(),
                command.shippingAddress()
        );

        for (int i = 0; i < command.lines().size(); i++) {
            CreateOrderLineCommand line = command.lines().get(i);
            ProductVariantSummary variant = variants.get(i);

            order.addItem(
                    variant.id(),
                    variant.sku(),
                    variant.name(),
                    variant.price(),
                    variant.currency(),
                    line.quantity()
            );
        }

        return orderRepository.save(order);
    }

    /**
     * Adds a further line to an order that has not left CREATED yet, snapshotting
     * the catalogue price exactly as {@link #create} does. The order itself
     * refuses the line once it has moved on, so what was reserved or paid for can
     * never change underneath.
     */
    @Transactional
    public Order addItem(UUID orderId, CreateOrderLineCommand line) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));

        ProductVariantSummary variant =
                resolveOrderableVariants(List.of(line)).getFirst();

        order.addItem(
                variant.id(),
                variant.sku(),
                variant.name(),
                variant.price(),
                variant.currency(),
                line.quantity()
        );

        return order;
    }

    /**
     * Reserves stock for the order, then records the outcome on the order.
     *
     * <p>Deliberately <strong>not</strong> transactional. On failure the stock
     * changes must disappear while the cancellation must survive, and a single
     * transaction cannot do both — the rollback that undoes the reservation
     * would take the cancellation with it. So each step runs in its own
     * transaction, and this method sequences them.
     *
     * @throws NoInventoryForVariantException if stock is short; the order has
     *                                        been cancelled by the time it is
     *                                        thrown
     */
    public Order reserveInventory(UUID orderId) {
        Order order = getById(orderId);

        requireReservable(order);

        List<ReserveStockLine> lines = order.getItems()
                .stream()
                .map(item -> new ReserveStockLine(
                        item.getProductVariantId(),
                        item.getQuantity()
                ))
                .toList();

        try {
            reservationService.reserve(
                    new ReserveStockCommand(orderId, lines)
            );
        } catch (NoInventoryForVariantException | InsufficientStockException
                 shortOfStock) {
            // Stock is short: the reservation rolled back, so nothing is held.
            // Cancel in a fresh transaction and let the caller see why.
            orderStateWriter.cancel(
                    orderId,
                    "Insufficient stock: " + shortOfStock.getMessage()
            );

            throw shortOfStock;
        }

        return orderStateWriter.transitionTo(
                orderId,
                OrderStatus.INVENTORY_RESERVED
        );
    }

    public Order cancel(UUID orderId, String reason) {
        return orderStateWriter.cancel(orderId, reason);
    }

    public Order transitionTo(UUID orderId, OrderStatus target) {
        return orderStateWriter.transitionTo(orderId, target);
    }

    private void requireReservable(Order order) {
        if (order.getItems().isEmpty()) {
            throw new EmptyOrderException();
        }

        if (!order.getStatus().canTransitionTo(OrderStatus.INVENTORY_RESERVED)) {
            throw new InvalidOrderStatusTransitionException(
                    order.getId(),
                    order.getStatus(),
                    OrderStatus.INVENTORY_RESERVED
            );
        }
    }

    @Transactional(readOnly = true)
    public Order getById(UUID orderId) {
        return orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    /**
     * Read model for other modules — they must not hold the {@link Order}
     * entity or reach {@code OrderRepository}.
     */
    @Transactional(readOnly = true)
    public Optional<OrderSummary> findSummaryById(UUID orderId) {
        return orderRepository.findById(orderId).map(OrderSummary::from);
    }

    /**
     * How many orders the customer has placed since {@code since}.
     *
     * <p>Exists for the payment module's velocity rule — that module must reach
     * order data through this service rather than through
     * {@code OrderRepository}.
     */
    @Transactional(readOnly = true)
    public long countOrdersForCustomerSince(
            UUID customerId,
            OffsetDateTime since
    ) {
        return orderRepository.countByCustomerIdAndCreatedAtAfter(
                customerId,
                since
        );
    }

    @Transactional(readOnly = true)
    public Page<Order> getByCustomer(UUID customerId, int page, int size) {
        requireExistingCustomer(customerId);

        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        return orderRepository.findAllByCustomerId(customerId, pageRequest);
    }

    private CustomerSummary requireOrderingCustomer(UUID customerId) {
        CustomerSummary customer = requireExistingCustomer(customerId);

        if (!customer.active()) {
            throw new InactiveCustomerException(customerId);
        }

        return customer;
    }

    private CustomerSummary requireExistingCustomer(UUID customerId) {
        return customerService.findSummaryById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    /**
     * Resolves each requested line to its catalogue variant, in the same order,
     * failing if any variant is missing or cannot be ordered.
     */
    private List<ProductVariantSummary> resolveOrderableVariants(
            List<CreateOrderLineCommand> lines
    ) {
        List<ProductVariantSummary> variants = new ArrayList<>(lines.size());

        for (CreateOrderLineCommand line : lines) {
            ProductVariantSummary variant = productService
                    .findVariantSummaryById(line.productVariantId())
                    .orElseThrow(() -> new ProductVariantNotFoundException(
                            line.productVariantId()
                    ));

            if (!variant.orderable()) {
                throw new InactiveProductVariantException(
                        variant.id(),
                        variant.sku(),
                        variant.active()
                                ? "its product is " + variant.productStatus()
                                : "the variant is inactive"
                );
            }

            variants.add(variant);
        }

        return variants;
    }

    private String nextOrderNo() {
        return ORDER_NUMBER_PREFIX
                + "%06d".formatted(orderRepository.nextOrderNumber());
    }
}
