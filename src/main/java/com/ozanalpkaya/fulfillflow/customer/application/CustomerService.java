package com.ozanalpkaya.fulfillflow.customer.application;

import com.ozanalpkaya.fulfillflow.customer.domain.Customer;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerEmailAlreadyExistsException;
import com.ozanalpkaya.fulfillflow.customer.exception.CustomerNotFoundException;
import com.ozanalpkaya.fulfillflow.customer.persistence.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class CustomerService {

    private static final String CUSTOMER_NUMBER_PREFIX = "CUS-";

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @Transactional
    public Customer create(
            String firstName,
            String lastName,
            String email,
            String phone
    ) {
        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        if (customerRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new CustomerEmailAlreadyExistsException(normalizedEmail);
        }

        long sequenceValue = customerRepository.nextCustomerNumber();

        String customerNo = CUSTOMER_NUMBER_PREFIX
                + "%06d".formatted(sequenceValue);

        Customer customer = Customer.create(
                customerNo,
                firstName.trim(),
                lastName.trim(),
                normalizedEmail,
                normalizeOptional(phone)
        );

        return customerRepository.save(customer);
    }

    @Transactional(readOnly = true)
    public Customer getById(UUID customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new CustomerNotFoundException(customerId)
                );
    }

    /**
     * Read model for other modules — they must not use {@code CustomerRepository}
     * directly.
     */
    @Transactional(readOnly = true)
    public Optional<CustomerSummary> findSummaryById(UUID customerId) {
        return customerRepository.findById(customerId)
                .map(CustomerSummary::from);
    }

    @Transactional(readOnly = true)
    public Page<Customer> getAll(int page, int size) {
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        return customerRepository.findAll(pageRequest);
    }

    @Transactional
    public Customer update(
            UUID customerId,
            String firstName,
            String lastName,
            String email,
            String phone
    ) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new CustomerNotFoundException(customerId)
                );

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        customerRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(existingCustomer ->
                        !existingCustomer.getId().equals(customerId)
                )
                .ifPresent(existingCustomer -> {
                    throw new CustomerEmailAlreadyExistsException(
                            normalizedEmail
                    );
                });

        customer.updateContactInformation(
                firstName.trim(),
                lastName.trim(),
                normalizedEmail,
                normalizeOptional(phone)
        );

        return customer;
    }

    @Transactional
    public void deactivate(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() ->
                        new CustomerNotFoundException(customerId)
                );

        customer.deactivate();
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}
