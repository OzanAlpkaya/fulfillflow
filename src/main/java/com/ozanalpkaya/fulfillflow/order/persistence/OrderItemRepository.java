package com.ozanalpkaya.fulfillflow.order.persistence;

import com.ozanalpkaya.fulfillflow.order.domain.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    List<OrderItem> findAllByOrderIdOrderByCreatedAtAsc(UUID orderId);
}
