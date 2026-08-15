package com.ozanalpkaya.fulfillflow.order.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The order lifecycle, with the transitions that are legal between its states.
 *
 * <p>All seven states are defined now even though Sprint 3 only drives
 * {@code CREATED} and {@code CANCELLED}; the later sprints noted against each
 * transition fill in the rest without needing to widen the database
 * {@code CHECK} constraint each time.
 */
public enum OrderStatus {

    CREATED,
    INVENTORY_RESERVED,
    CONFIRMED,
    CANCELLED,
    PAYMENT_FAILED,
    SHIPPED,
    DELIVERED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS;

    static {
        EnumMap<OrderStatus, Set<OrderStatus>> transitions =
                new EnumMap<>(OrderStatus.class);

        // Sprint 4 reserves stock; Sprint 3 can cancel outright
        transitions.put(CREATED, EnumSet.of(INVENTORY_RESERVED, CANCELLED));

        // Sprint 5 takes payment against a reserved order
        transitions.put(
                INVENTORY_RESERVED,
                EnumSet.of(CONFIRMED, PAYMENT_FAILED, CANCELLED)
        );

        // Sprint 5 allows a retry, or gives up and cancels
        transitions.put(PAYMENT_FAILED, EnumSet.of(CONFIRMED, CANCELLED));

        // Sprint 11 ships a confirmed order
        transitions.put(CONFIRMED, EnumSet.of(SHIPPED, CANCELLED));
        transitions.put(SHIPPED, EnumSet.of(DELIVERED));

        transitions.put(DELIVERED, EnumSet.noneOf(OrderStatus.class));
        transitions.put(CANCELLED, EnumSet.noneOf(OrderStatus.class));

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    public boolean canTransitionTo(OrderStatus target) {
        return ALLOWED_TRANSITIONS.get(this).contains(target);
    }

    public Set<OrderStatus> allowedNextStates() {
        return Collections.unmodifiableSet(ALLOWED_TRANSITIONS.get(this));
    }

    public boolean isTerminal() {
        return ALLOWED_TRANSITIONS.get(this).isEmpty();
    }
}
