package com.ozanalpkaya.fulfillflow.order.application;

import com.ozanalpkaya.fulfillflow.customer.application.CustomerService;
import com.ozanalpkaya.fulfillflow.inventory.application.ReservationService;
import com.ozanalpkaya.fulfillflow.inventory.application.ReserveStockCommand;
import com.ozanalpkaya.fulfillflow.inventory.exception.NoInventoryForVariantException;
import com.ozanalpkaya.fulfillflow.customer.application.CustomerSummary;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerNotFoundException;
import com.ozanalpkaya.fulfillflow.order.domain.Order;
import com.ozanalpkaya.fulfillflow.order.domain.OrderStatus;
import com.ozanalpkaya.fulfillflow.order.exception.DuplicateOrderLineException;
import com.ozanalpkaya.fulfillflow.order.exception.EmptyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveCustomerException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveProductVariantException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderStatusTransitionException;
import com.ozanalpkaya.fulfillflow.order.exception.MixedCurrencyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotFoundException;
import com.ozanalpkaya.fulfillflow.order.persistence.OrderRepository;
import com.ozanalpkaya.fulfillflow.product.application.ProductService;
import com.ozanalpkaya.fulfillflow.product.application.ProductVariantSummary;
import com.ozanalpkaya.fulfillflow.product.domain.ProductStatus;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID VARIANT_A = UUID.randomUUID();
    private static final UUID VARIANT_B = UUID.randomUUID();

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private CustomerService customerService;

    @Mock
    private ProductService productService;

    @Mock
    private ReservationService reservationService;

    @Mock
    private OrderStateWriter orderStateWriter;

    @InjectMocks
    private OrderService orderService;

    // --- fixtures -----------------------------------------------------------

    private CustomerSummary customer(boolean active) {
        return new CustomerSummary(
                CUSTOMER_ID,
                "CUS-000001",
                "buyer@example.com",
                active,
                OffsetDateTime.now().minusYears(1)
        );
    }

    private ProductVariantSummary variant(
            UUID id,
            String sku,
            String price,
            String currency,
            boolean variantActive,
            ProductStatus productStatus
    ) {
        return new ProductVariantSummary(
                id,
                UUID.randomUUID(),
                sku,
                "Product " + sku,
                new BigDecimal(price),
                currency,
                variantActive,
                productStatus,
                variantActive && productStatus == ProductStatus.ACTIVE
        );
    }

    private ProductVariantSummary orderableVariant(
            UUID id,
            String sku,
            String price
    ) {
        return variant(id, sku, price, "TRY", true, ProductStatus.ACTIVE);
    }

    private void givenSequenceAndSave() {
        when(orderRepository.nextOrderNumber()).thenReturn(7L);
        when(orderRepository.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private CreateOrderCommand commandOf(CreateOrderLineCommand... lines) {
        return new CreateOrderCommand(CUSTOMER_ID, List.of(lines), null, null);
    }

    // --- happy path ---------------------------------------------------------

    @Test
    void shouldCreateAnOrderSnapshottingCatalogPrices() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(orderableVariant(VARIANT_A, "SKU-A", "19.99")));
        when(productService.findVariantSummaryById(VARIANT_B))
                .thenReturn(Optional.of(orderableVariant(VARIANT_B, "SKU-B", "5.50")));
        givenSequenceAndSave();

        Order order = orderService.create(commandOf(
                new CreateOrderLineCommand(VARIANT_A, 3),
                new CreateOrderLineCommand(VARIANT_B, 2)
        ));

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CREATED);
        assertThat(order.getCurrency()).isEqualTo("TRY");
        assertThat(order.getItems()).hasSize(2);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("70.97");

        assertThat(order.getItems().getFirst().getUnitPrice())
                .as("the price is taken from the catalogue, not the request")
                .isEqualByComparingTo("19.99");
        assertThat(order.getItems().getFirst().getSku()).isEqualTo("SKU-A");
    }

    @Test
    void shouldFormatTheOrderNumberFromTheSequence() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(orderableVariant(VARIANT_A, "SKU-A", "10.00")));
        givenSequenceAndSave();

        Order order = orderService.create(
                commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
        );

        assertThat(order.getOrderNo()).isEqualTo("ORD-000007");
    }

    // --- validation ---------------------------------------------------------

    @Test
    void shouldRejectAnOrderWithNoLines() {
        assertThatExceptionOfType(EmptyOrderException.class)
                .isThrownBy(() -> orderService.create(
                        new CreateOrderCommand(CUSTOMER_ID, List.of(), null, null)
                ));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRejectAnOrderWithNullLines() {
        assertThatExceptionOfType(EmptyOrderException.class)
                .isThrownBy(() -> orderService.create(
                        new CreateOrderCommand(CUSTOMER_ID, null, null, null)
                ));
    }

    @Test
    void shouldRejectAnUnknownCustomer() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(CustomerNotFoundException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRejectAnInactiveCustomer() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(false)));

        assertThatExceptionOfType(InactiveCustomerException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRejectAnUnknownProductVariant() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(ProductVariantNotFoundException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRejectAnInactiveVariant() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(variant(
                        VARIANT_A, "SKU-A", "10.00", "TRY",
                        false, ProductStatus.ACTIVE
                )));

        assertThatExceptionOfType(InactiveProductVariantException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ));
    }

    @Test
    void shouldRejectAVariantWhoseProductIsNotActive() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(variant(
                        VARIANT_A, "SKU-A", "10.00", "TRY",
                        true, ProductStatus.DEACTIVATED
                )));

        assertThatExceptionOfType(InactiveProductVariantException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ))
                .withMessageContaining("DEACTIVATED");
    }

    @Test
    void shouldRejectADraftProductEvenWhenTheVariantIsActive() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(variant(
                        VARIANT_A, "SKU-A", "10.00", "TRY",
                        true, ProductStatus.DRAFT
                )));

        assertThatExceptionOfType(InactiveProductVariantException.class)
                .isThrownBy(() -> orderService.create(
                        commandOf(new CreateOrderLineCommand(VARIANT_A, 1))
                ));
    }

    @Test
    void shouldRejectTheSameVariantTwiceInOneOrder() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(orderableVariant(VARIANT_A, "SKU-A", "10.00")));
        givenSequenceAndSave();

        assertThatExceptionOfType(DuplicateOrderLineException.class)
                .isThrownBy(() -> orderService.create(commandOf(
                        new CreateOrderLineCommand(VARIANT_A, 1),
                        new CreateOrderLineCommand(VARIANT_A, 2)
                )));

        verify(orderRepository, never()).save(any());
    }

    @Test
    void shouldRejectLinesInDifferentCurrencies() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer(true)));
        when(productService.findVariantSummaryById(VARIANT_A))
                .thenReturn(Optional.of(orderableVariant(VARIANT_A, "SKU-A", "10.00")));
        when(productService.findVariantSummaryById(VARIANT_B))
                .thenReturn(Optional.of(variant(
                        VARIANT_B, "SKU-B", "20.00", "USD",
                        true, ProductStatus.ACTIVE
                )));
        givenSequenceAndSave();

        assertThatExceptionOfType(MixedCurrencyOrderException.class)
                .isThrownBy(() -> orderService.create(commandOf(
                        new CreateOrderLineCommand(VARIANT_A, 1),
                        new CreateOrderLineCommand(VARIANT_B, 1)
                )));

        verify(orderRepository, never()).save(any());
    }

    // --- cancel and reads ---------------------------------------------------

    @Test
    void shouldCancelThroughTheStateWriterSoItGetsItsOwnTransaction() {
        UUID orderId = UUID.randomUUID();

        orderService.cancel(orderId, "out of stock");

        verify(orderStateWriter).cancel(orderId, "out of stock");
    }

    @Test
    void shouldReserveStockThenMarkTheOrderReserved() {
        Order order = orderWithOneLine();

        when(orderRepository.findWithItemsById(order.getId()))
                .thenReturn(Optional.of(order));

        orderService.reserveInventory(order.getId());

        ArgumentCaptor<ReserveStockCommand> captor =
                ArgumentCaptor.forClass(ReserveStockCommand.class);
        verify(reservationService).reserve(captor.capture());

        assertThat(captor.getValue().lines())
                .singleElement()
                .satisfies(line -> {
                    assertThat(line.productVariantId()).isEqualTo(VARIANT_A);
                    assertThat(line.quantity()).isEqualTo(2);
                });

        verify(orderStateWriter).transitionTo(
                order.getId(),
                OrderStatus.INVENTORY_RESERVED
        );
    }

    @Test
    void shouldCancelTheOrderWhenStockIsShortAndRethrow() {
        Order order = orderWithOneLine();

        when(orderRepository.findWithItemsById(order.getId()))
                .thenReturn(Optional.of(order));
        when(reservationService.reserve(any(ReserveStockCommand.class)))
                .thenThrow(new NoInventoryForVariantException(VARIANT_A, 2));

        assertThatExceptionOfType(NoInventoryForVariantException.class)
                .isThrownBy(() ->
                        orderService.reserveInventory(order.getId())
                );

        verify(orderStateWriter).cancel(eq(order.getId()), anyString());
        verify(orderStateWriter, never()).transitionTo(
                order.getId(),
                OrderStatus.INVENTORY_RESERVED
        );
    }

    @Test
    void shouldRefuseToReserveAnOrderThatHasAlreadyLeftCreated() {
        Order order = orderWithOneLine();
        order.transitionTo(OrderStatus.INVENTORY_RESERVED);

        when(orderRepository.findWithItemsById(order.getId()))
                .thenReturn(Optional.of(order));

        assertThatExceptionOfType(InvalidOrderStatusTransitionException.class)
                .isThrownBy(() ->
                        orderService.reserveInventory(order.getId())
                );

        verify(reservationService, never())
                .reserve(any(ReserveStockCommand.class));
    }

    private Order orderWithOneLine() {
        Order order = Order.create("ORD-000001", CUSTOMER_ID, "TRY", null, null);
        order.addItem(
                VARIANT_A, "SKU-A", "Product",
                new BigDecimal("10.00"), "TRY", 2
        );

        return order;
    }

    @Test
    void shouldAddALineToAnExistingOrder() {
        Order order = Order.create("ORD-000001", CUSTOMER_ID, "TRY", null, null);
        order.addItem(
                VARIANT_A, "SKU-A", "Product",
                new BigDecimal("10.00"), "TRY", 1
        );

        when(orderRepository.findWithItemsById(order.getId()))
                .thenReturn(Optional.of(order));
        when(productService.findVariantSummaryById(VARIANT_B))
                .thenReturn(Optional.of(orderableVariant(VARIANT_B, "SKU-B", "2.50")));

        Order updated = orderService.addItem(
                order.getId(),
                new CreateOrderLineCommand(VARIANT_B, 4)
        );

        assertThat(updated.getItems()).hasSize(2);
        assertThat(updated.getTotalAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    void shouldRejectAddingAnInactiveVariantToAnExistingOrder() {
        Order order = Order.create("ORD-000001", CUSTOMER_ID, "TRY", null, null);

        when(orderRepository.findWithItemsById(order.getId()))
                .thenReturn(Optional.of(order));
        when(productService.findVariantSummaryById(VARIANT_B))
                .thenReturn(Optional.of(variant(
                        VARIANT_B, "SKU-B", "2.50", "TRY",
                        false, ProductStatus.ACTIVE
                )));

        assertThatExceptionOfType(InactiveProductVariantException.class)
                .isThrownBy(() -> orderService.addItem(
                        order.getId(),
                        new CreateOrderLineCommand(VARIANT_B, 1)
                ));
    }

    @Test
    void shouldFailToAddALineToAnUnknownOrder() {
        UUID unknownId = UUID.randomUUID();
        when(orderRepository.findWithItemsById(unknownId))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> orderService.addItem(
                        unknownId,
                        new CreateOrderLineCommand(VARIANT_A, 1)
                ));
    }

    @Test
    void shouldFailToReadAnUnknownOrder() {
        UUID unknownId = UUID.randomUUID();
        when(orderRepository.findWithItemsById(unknownId))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(OrderNotFoundException.class)
                .isThrownBy(() -> orderService.getById(unknownId));
    }

    @Test
    void shouldFailToListOrdersForAnUnknownCustomer() {
        when(customerService.findSummaryById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(CustomerNotFoundException.class)
                .isThrownBy(() -> orderService.getByCustomer(CUSTOMER_ID, 0, 20));
    }
}
