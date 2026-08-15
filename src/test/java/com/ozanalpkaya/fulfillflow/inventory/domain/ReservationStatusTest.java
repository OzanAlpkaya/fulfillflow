package com.ozanalpkaya.fulfillflow.inventory.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReservationStatusTest {

    @ParameterizedTest
    @CsvSource({
            "ACTIVE, CONFIRMED",
            "ACTIVE, RELEASED",
            "ACTIVE, EXPIRED"
    })
    void shouldAllowLeavingActive(
            ReservationStatus from,
            ReservationStatus to
    ) {
        assertThat(from.canTransitionTo(to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "CONFIRMED, RELEASED",
            "CONFIRMED, ACTIVE",
            "RELEASED,  ACTIVE",
            "RELEASED,  CONFIRMED",
            "EXPIRED,   ACTIVE",
            "EXPIRED,   RELEASED"
    })
    void shouldRefuseToReviveAFinishedReservation(
            ReservationStatus from,
            ReservationStatus to
    ) {
        assertThat(from.canTransitionTo(to)).isFalse();
    }

    @Test
    void onlyActiveShouldHoldStock() {
        assertThat(ReservationStatus.ACTIVE.holdsStock()).isTrue();
        assertThat(ReservationStatus.CONFIRMED.holdsStock()).isFalse();
        assertThat(ReservationStatus.RELEASED.holdsStock()).isFalse();
        assertThat(ReservationStatus.EXPIRED.holdsStock()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(ReservationStatus.class)
    void shouldNeverAllowATransitionToItself(ReservationStatus status) {
        assertThat(status.canTransitionTo(status)).isFalse();
    }
}
