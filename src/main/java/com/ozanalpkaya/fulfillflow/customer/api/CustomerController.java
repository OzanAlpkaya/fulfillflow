package com.ozanalpkaya.fulfillflow.customer.api;

import com.ozanalpkaya.fulfillflow.customer.application.CustomerService;
import com.ozanalpkaya.fulfillflow.customer.domain.Customer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import org.springframework.data.domain.Page;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    public ResponseEntity<CustomerResponse> create(
            @Valid @RequestBody CreateCustomerRequest request
    ) {
        Customer customer = customerService.create(
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phone()
        );

        CustomerResponse response = CustomerResponse.from(customer);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/{customerId}")
    public CustomerResponse getById(
            @PathVariable UUID customerId
    ) {
        Customer customer = customerService.getById(customerId);

        return CustomerResponse.from(customer);
    }

    @GetMapping
    public CustomerPageResponse getAll(
            @RequestParam(defaultValue = "0")
            @Min(0)
            int page,

            @RequestParam(defaultValue = "20")
            @Min(1)
            @Max(100)
            int size
    ) {
        Page<Customer> customerPage = customerService.getAll(page, size);

        Page<CustomerResponse> responsePage = customerPage.map(
                CustomerResponse::from
        );

        return CustomerPageResponse.from(responsePage);
    }

    @PutMapping("/{customerId}")
    public CustomerResponse update(
            @PathVariable UUID customerId,
            @Valid @RequestBody UpdateCustomerRequest request
    ) {
        Customer customer = customerService.update(
                customerId,
                request.firstName(),
                request.lastName(),
                request.email(),
                request.phone()
        );

        return CustomerResponse.from(customer);
    }

    @PatchMapping("/{customerId}/deactivate")
    public ResponseEntity<Void> deactivate(
            @PathVariable UUID customerId
    ) {
        customerService.deactivate(customerId);

        return ResponseEntity.noContent().build();
    }
}