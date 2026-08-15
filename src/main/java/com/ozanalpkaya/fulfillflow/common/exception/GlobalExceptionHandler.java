package com.ozanalpkaya.fulfillflow.common.exception;

import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseCodeAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InsufficientStockException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InvalidStockQuantityException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryConcurrentUpdateException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InventoryItemNotFoundException;
import com.ozanalpkaya.fulfillflow.inventory.exception.InvalidReservationTransitionException;
import com.ozanalpkaya.fulfillflow.inventory.exception.NoInventoryForVariantException;
import com.ozanalpkaya.fulfillflow.inventory.exception.ReservationAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.inventory.exception.ReservationNotFoundException;
import com.ozanalpkaya.fulfillflow.order.exception.DuplicateOrderLineException;
import com.ozanalpkaya.fulfillflow.order.exception.EmptyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveCustomerException;
import com.ozanalpkaya.fulfillflow.order.exception.InactiveProductVariantException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderQuantityException;
import com.ozanalpkaya.fulfillflow.order.exception.InvalidOrderStatusTransitionException;
import com.ozanalpkaya.fulfillflow.order.exception.MixedCurrencyOrderException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotFoundException;
import com.ozanalpkaya.fulfillflow.order.exception.OrderNotModifiableException;
import com.ozanalpkaya.fulfillflow.payment.exception.InvalidPaymentStatusTransitionException;
import com.ozanalpkaya.fulfillflow.payment.exception.OrderNotPayableException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotFoundException;
import com.ozanalpkaya.fulfillflow.payment.exception.PaymentNotUnderReviewException;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerEmailAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerNotFoundException;
import com.ozanalpkaya.fulfillflow.product.exception.DuplicateSkuInRequestException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductSkuAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductNotFoundException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductHasNoActiveVariantException;
import com.ozanalpkaya.fulfillflow.product.exception.ProductVariantNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.util.ArrayList;
import java.util.List;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(WarehouseCodeAlreadyExistsException.class)
    public ProblemDetail handleWarehouseCodeAlreadyExists(
            WarehouseCodeAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Warehouse code already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/warehouse-code-already-exists"
        ));

        return problem;
    }

    @ExceptionHandler(CustomerEmailAlreadyExistsException.class)
    public ProblemDetail handleCustomerEmailAlreadyExists(
            CustomerEmailAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Customer email already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/customer-email-already-exists"
        ));

        return problem;
    }

    @ExceptionHandler(CustomerNotFoundException.class)
    public ProblemDetail handleCustomerNotFound(
            CustomerNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Customer not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/customer-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(ProductSkuAlreadyExistsException.class)
    public ProblemDetail handleProductSkuAlreadyExists(
            ProductSkuAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Product SKU already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/product-sku-already-exists"
        ));

        return problem;
    }

    @ExceptionHandler(DuplicateSkuInRequestException.class)
    public ProblemDetail handleDuplicateSkuInRequest(
            DuplicateSkuInRequestException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Duplicate SKU in request");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/duplicate-sku-in-request"
        ));

        return problem;
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ProblemDetail handleProductNotFound(
            ProductNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Product not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/product-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(ProductHasNoActiveVariantException.class)
    public ProblemDetail handleProductHasNoActiveVariant(
            ProductHasNoActiveVariantException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Product has no active variant");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/product-has-no-active-variant"
        ));

        return problem;
    }

    @ExceptionHandler(ProductVariantNotFoundException.class)
    public ProblemDetail handleProductVariantNotFound(
            ProductVariantNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Product variant not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/product-variant-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(WarehouseNotFoundException.class)
    public ProblemDetail handleWarehouseNotFound(
            WarehouseNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Warehouse not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/warehouse-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(InventoryItemNotFoundException.class)
    public ProblemDetail handleInventoryItemNotFound(
            InventoryItemNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Inventory item not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/inventory-item-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(InventoryItemAlreadyExistsException.class)
    public ProblemDetail handleInventoryItemAlreadyExists(
            InventoryItemAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Inventory item already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/inventory-item-already-exists"
        ));

        return problem;
    }

    @ExceptionHandler(InsufficientStockException.class)
    public ProblemDetail handleInsufficientStock(
            InsufficientStockException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Insufficient stock");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/insufficient-stock"
        ));
        problem.setProperty("availableQuantity", exception.getAvailableQuantity());
        problem.setProperty("requestedQuantity", exception.getRequestedQuantity());

        return problem;
    }

    @ExceptionHandler(InvalidStockQuantityException.class)
    public ProblemDetail handleInvalidStockQuantity(
            InvalidStockQuantityException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Invalid stock quantity");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/invalid-stock-quantity"
        ));

        return problem;
    }

    @ExceptionHandler(InventoryConcurrentUpdateException.class)
    public ProblemDetail handleInventoryConcurrentUpdate(
            InventoryConcurrentUpdateException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Concurrent inventory update");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/inventory-concurrent-update"
        ));

        return problem;
    }

    @ExceptionHandler(OrderNotFoundException.class)
    public ProblemDetail handleOrderNotFound(
            OrderNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Order not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/order-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(EmptyOrderException.class)
    public ProblemDetail handleEmptyOrder(EmptyOrderException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Empty order");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/empty-order"
        ));

        return problem;
    }

    @ExceptionHandler(InvalidOrderQuantityException.class)
    public ProblemDetail handleInvalidOrderQuantity(
            InvalidOrderQuantityException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Invalid order quantity");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/invalid-order-quantity"
        ));

        return problem;
    }

    @ExceptionHandler(DuplicateOrderLineException.class)
    public ProblemDetail handleDuplicateOrderLine(
            DuplicateOrderLineException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Duplicate order line");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/duplicate-order-line"
        ));

        return problem;
    }

    @ExceptionHandler(MixedCurrencyOrderException.class)
    public ProblemDetail handleMixedCurrencyOrder(
            MixedCurrencyOrderException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Mixed currency order");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/mixed-currency-order"
        ));

        return problem;
    }

    @ExceptionHandler(InactiveCustomerException.class)
    public ProblemDetail handleInactiveCustomer(
            InactiveCustomerException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Inactive customer");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/inactive-customer"
        ));

        return problem;
    }

    @ExceptionHandler(InactiveProductVariantException.class)
    public ProblemDetail handleInactiveProductVariant(
            InactiveProductVariantException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Inactive product variant");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/inactive-product-variant"
        ));

        return problem;
    }

    @ExceptionHandler(InvalidOrderStatusTransitionException.class)
    public ProblemDetail handleInvalidOrderStatusTransition(
            InvalidOrderStatusTransitionException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Invalid order status transition");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/invalid-order-status-transition"
        ));
        problem.setProperty("currentStatus", exception.getCurrentStatus().name());
        problem.setProperty("targetStatus", exception.getTargetStatus().name());

        return problem;
    }

    @ExceptionHandler(OrderNotModifiableException.class)
    public ProblemDetail handleOrderNotModifiable(
            OrderNotModifiableException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Order not modifiable");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/order-not-modifiable"
        ));

        return problem;
    }

    @ExceptionHandler(NoInventoryForVariantException.class)
    public ProblemDetail handleNoInventoryForVariant(
            NoInventoryForVariantException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Insufficient stock to reserve");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/insufficient-stock-to-reserve"
        ));
        problem.setProperty(
                "productVariantId",
                exception.getProductVariantId().toString()
        );
        problem.setProperty(
                "requestedQuantity",
                exception.getRequestedQuantity()
        );

        return problem;
    }

    @ExceptionHandler(ReservationAlreadyExistsException.class)
    public ProblemDetail handleReservationAlreadyExists(
            ReservationAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Reservation already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/reservation-already-exists"
        ));

        return problem;
    }

    @ExceptionHandler(ReservationNotFoundException.class)
    public ProblemDetail handleReservationNotFound(
            ReservationNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Reservation not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/reservation-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(InvalidReservationTransitionException.class)
    public ProblemDetail handleInvalidReservationTransition(
            InvalidReservationTransitionException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Invalid reservation transition");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/invalid-reservation-transition"
        ));
        problem.setProperty("currentStatus", exception.getCurrentStatus().name());
        problem.setProperty("targetStatus", exception.getTargetStatus().name());

        return problem;
    }

    @ExceptionHandler(PaymentNotFoundException.class)
    public ProblemDetail handlePaymentNotFound(
            PaymentNotFoundException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Payment not found");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/payment-not-found"
        ));

        return problem;
    }

    @ExceptionHandler(PaymentAlreadyExistsException.class)
    public ProblemDetail handlePaymentAlreadyExists(
            PaymentAlreadyExistsException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Payment already exists");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/payment-already-exists"
        ));
        problem.setProperty(
                "existingPaymentId",
                exception.getExistingPaymentId().toString()
        );
        problem.setProperty(
                "existingStatus",
                exception.getExistingStatus().name()
        );

        return problem;
    }

    @ExceptionHandler(OrderNotPayableException.class)
    public ProblemDetail handleOrderNotPayable(
            OrderNotPayableException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Order not payable");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/order-not-payable"
        ));
        problem.setProperty("currentStatus", exception.getCurrentStatus().name());

        return problem;
    }

    @ExceptionHandler(PaymentNotUnderReviewException.class)
    public ProblemDetail handlePaymentNotUnderReview(
            PaymentNotUnderReviewException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Payment not under review");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/payment-not-under-review"
        ));
        problem.setProperty("currentStatus", exception.getCurrentStatus().name());

        return problem;
    }

    @ExceptionHandler(InvalidPaymentStatusTransitionException.class)
    public ProblemDetail handleInvalidPaymentStatusTransition(
            InvalidPaymentStatusTransitionException exception
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage()
        );

        problem.setTitle("Invalid payment status transition");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/invalid-payment-status-transition"
        ));
        problem.setProperty("currentStatus", exception.getCurrentStatus().name());
        problem.setProperty("targetStatus", exception.getTargetStatus().name());

        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(
            MethodArgumentNotValidException exception
    ) {
        Map<String, String> errors = new LinkedHashMap<>();

        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(
                    fieldError.getField(),
                    fieldError.getDefaultMessage()
            );
        }

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more request fields are invalid."
        );

        problem.setTitle("Validation failed");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/validation-failed"
        ));
        problem.setProperty("errors", errors);

        return problem;
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleMethodValidation(
            HandlerMethodValidationException exception
    ) {
        List<String> errors = new ArrayList<>();

        exception.getParameterValidationResults().forEach(result ->
                result.getResolvableErrors().forEach(error ->
                        errors.add(error.getDefaultMessage())
                )
        );

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more request parameters are invalid."
        );

        problem.setTitle("Request parameter validation failed");
        problem.setType(URI.create(
                "https://fulfillflow.dev/problems/request-parameter-validation-failed"
        ));
        problem.setProperty("errors", errors);

        return problem;
    }
}
