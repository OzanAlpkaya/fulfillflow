package com.ozanalpkaya.fulfillflow.customer.application;

import com.ozanalpkaya.fulfillflow.customer.domain.Customer;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Read model other modules use to check a customer without reaching into the
 * customer module's repository or entity.
 *
 * <p>{@code createdAt} is here for Sprint 5's "new customer placing a high-value
 * order" risk rule — how long the account has existed is the only thing that
 * rule needs.
 */
public record CustomerSummary(
        UUID id,
        String customerNo,
        String email,
        boolean active,
        OffsetDateTime createdAt
) {

    static CustomerSummary from(Customer customer) {
        return new CustomerSummary(
                customer.getId(),
                customer.getCustomerNo(),
                customer.getEmail(),
                customer.isActive(),
                customer.getCreatedAt()
        );
    }
}
