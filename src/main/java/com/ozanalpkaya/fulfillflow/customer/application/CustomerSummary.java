package com.ozanalpkaya.fulfillflow.customer.application;

import com.ozanalpkaya.fulfillflow.customer.domain.Customer;

import java.util.UUID;

/**
 * Read model other modules use to check a customer without reaching into the
 * customer module's repository or entity.
 */
public record CustomerSummary(
        UUID id,
        String customerNo,
        String email,
        boolean active
) {

    static CustomerSummary from(Customer customer) {
        return new CustomerSummary(
                customer.getId(),
                customer.getCustomerNo(),
                customer.getEmail(),
                customer.isActive()
        );
    }
}
