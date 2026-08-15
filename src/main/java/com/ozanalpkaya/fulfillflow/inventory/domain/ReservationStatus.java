package com.ozanalpkaya.fulfillflow.inventory.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The life of a reservation. {@code ACTIVE} is the only state holding stock;
 * every other state has already given it back or consumed it, so all three are
 * terminal.
 */
public enum ReservationStatus {

    ACTIVE,
    CONFIRMED,
    RELEASED,
    EXPIRED;

    private static final Map<ReservationStatus, Set<ReservationStatus>>
            ALLOWED_TRANSITIONS;

    static {
        EnumMap<ReservationStatus, Set<ReservationStatus>> transitions =
                new EnumMap<>(ReservationStatus.class);

        transitions.put(ACTIVE, EnumSet.of(CONFIRMED, RELEASED, EXPIRED));
        transitions.put(CONFIRMED, EnumSet.noneOf(ReservationStatus.class));
        transitions.put(RELEASED, EnumSet.noneOf(ReservationStatus.class));
        transitions.put(EXPIRED, EnumSet.noneOf(ReservationStatus.class));

        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    public boolean canTransitionTo(ReservationStatus target) {
        return ALLOWED_TRANSITIONS.get(this).contains(target);
    }

    public Set<ReservationStatus> allowedNextStates() {
        return Collections.unmodifiableSet(ALLOWED_TRANSITIONS.get(this));
    }

    /**
     * @return true while this reservation is still holding stock
     */
    public boolean holdsStock() {
        return this == ACTIVE;
    }
}
