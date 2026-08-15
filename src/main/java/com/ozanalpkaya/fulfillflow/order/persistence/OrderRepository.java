package com.ozanalpkaya.fulfillflow.order.persistence;

import com.ozanalpkaya.fulfillflow.order.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    Optional<Order> findByOrderNo(String orderNo);

    Page<Order> findAllByCustomerId(UUID customerId, Pageable pageable);

    long countByCustomerIdAndCreatedAtAfter(
            UUID customerId,
            OffsetDateTime createdAfter
    );

    /**
     * Loads the order together with its lines, so the detail response does not
     * trigger a second query per line.
     */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(UUID orderId);

    @NativeQuery("SELECT nextval('order_number_seq')")
    long nextOrderNumber();
}
