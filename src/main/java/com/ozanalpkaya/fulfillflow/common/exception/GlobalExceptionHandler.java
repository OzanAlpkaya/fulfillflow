package com.ozanalpkaya.fulfillflow.common.exception;

import com.ozanalpkaya.fulfillflow.warehouse.exception.WarehouseCodeAlreadyExistsException;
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