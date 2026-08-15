package com.ozanalpkaya.fulfillflow.customer.persistence;

import com.ozanalpkaya.fulfillflow.customer.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {

    Optional<Customer> findByCustomerNo(String customerNo);

    Optional<Customer> findByEmailIgnoreCase(String email);

    boolean existsByCustomerNo(String customerNo);

    boolean existsByEmailIgnoreCase(String email);

    @NativeQuery("SELECT nextval('customer_number_seq')")
    long nextCustomerNumber();
}
