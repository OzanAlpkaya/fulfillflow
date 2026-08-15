package com.ozanalpkaya.fulfillflow.order.api;

import com.ozanalpkaya.fulfillflow.order.application.CreateOrderCommand;
import com.ozanalpkaya.fulfillflow.order.application.CreateOrderLineCommand;
import com.ozanalpkaya.fulfillflow.order.application.OrderService;
import com.ozanalpkaya.fulfillflow.order.domain.Order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@Validated
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @Valid @RequestBody CreateOrderRequest request
    ) {
        CreateOrderCommand command = new CreateOrderCommand(
                request.customerId(),
                request.lines()
                        .stream()
                        .map(line -> new CreateOrderLineCommand(
                                line.productVariantId(),
                                line.quantity()
                        ))
                        .toList(),
                AddressRequest.toAddressOrNull(request.billingAddress()),
                AddressRequest.toAddressOrNull(request.shippingAddress())
        );

        Order order = orderService.create(command);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(OrderResponse.from(order));
    }

    @GetMapping("/{orderId}")
    public OrderResponse getById(@PathVariable UUID orderId) {
        return OrderResponse.from(orderService.getById(orderId));
    }

    @GetMapping
    public OrderPageResponse getByCustomer(
            @RequestParam UUID customerId,

            @RequestParam(defaultValue = "0")
            @Min(0)
            int page,

            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int size
    ) {
        Page<Order> orderPage =
                orderService.getByCustomer(customerId, page, size);

        return OrderPageResponse.from(
                orderPage.map(OrderSummaryResponse::from)
        );
    }

    @PostMapping("/{orderId}/items")
    public OrderResponse addItem(
            @PathVariable UUID orderId,
            @Valid @RequestBody CreateOrderLineRequest request
    ) {
        CreateOrderLineCommand command = new CreateOrderLineCommand(
                request.productVariantId(),
                request.quantity()
        );

        return OrderResponse.from(orderService.addItem(orderId, command));
    }

    @PostMapping("/{orderId}/reserve")
    public OrderResponse reserveInventory(@PathVariable UUID orderId) {
        return OrderResponse.from(orderService.reserveInventory(orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public OrderResponse cancel(
            @PathVariable UUID orderId,
            @Valid @RequestBody(required = false) CancelOrderRequest request
    ) {
        String reason = request == null ? null : request.reason();

        return OrderResponse.from(orderService.cancel(orderId, reason));
    }
}
