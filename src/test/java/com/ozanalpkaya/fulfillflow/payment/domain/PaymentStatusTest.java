package com.ozanalpkaya.fulfillflow.payment.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentStatusTest {

    @Test
    void aPendingPaymentCanBeHeldAuthorizedFailedOrCancelled() {
        assertThat(PaymentStatus.PENDING.allowedNextStates())
                .containsExactlyInAnyOrder(
                        PaymentStatus.PENDING_REVIEW,
                        PaymentStatus.AUTHORIZED,
                        PaymentStatus.FAILED,
                        PaymentStatus.CANCELLED
                );
    }

    @Test
    void aHeldPaymentIsOnlyEverMovedByAReviewer() {
        assertThat(PaymentStatus.PENDING_REVIEW.allowedNextStates())
                .containsExactlyInAnyOrder(
                        PaymentStatus.AUTHORIZED,
                        PaymentStatus.FAILED,
                        PaymentStatus.CANCELLED
                );
    }

    @Test
    void aHeldPaymentCannotSkipStraightToCaptured() {
        assertThat(PaymentStatus.PENDING_REVIEW
                .canTransitionTo(PaymentStatus.CAPTURED)).isFalse();
    }

    @Test
    void refundsAreReachableOnlyFromACapturedPayment() {
        assertThat(PaymentStatus.CAPTURED.allowedNextStates())
                .containsExactlyInAnyOrder(
                        PaymentStatus.REFUNDED,
                        PaymentStatus.PARTIALLY_REFUNDED
                );

        assertThat(PaymentStatus.PENDING
                .canTransitionTo(PaymentStatus.REFUNDED)).isFalse();
        assertThat(PaymentStatus.AUTHORIZED
                .canTransitionTo(PaymentStatus.REFUNDED)).isFalse();
    }

    @Test
    void failedCancelledAndRefundedAreTerminal() {
        assertThat(PaymentStatus.FAILED.isTerminal()).isTrue();
        assertThat(PaymentStatus.CANCELLED.isTerminal()).isTrue();
        assertThat(PaymentStatus.REFUNDED.isTerminal()).isTrue();
    }

    @Test
    void everyStatusHasATransitionEntry() {
        assertThat(Arrays.stream(PaymentStatus.values()))
                .allSatisfy(status ->
                        assertThat(status.allowedNextStates()).isNotNull()
                );
    }

    /**
     * The service check and the partial unique index both key off this. If it
     * ever disagrees with the migration's {@code WHERE status NOT IN (...)}
     * clause, an order becomes payable twice.
     */
    @ParameterizedTest
    @EnumSource(
            value = PaymentStatus.class,
            names = {"FAILED", "CANCELLED"}
    )
    void aFailedOrCancelledPaymentLeavesTheOrderPayableAgain(
            PaymentStatus status
    ) {
        assertThat(status.blocksFurtherPayment()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(
            value = PaymentStatus.class,
            names = {"FAILED", "CANCELLED"},
            mode = EnumSource.Mode.EXCLUDE
    )
    void everyOtherStatusBlocksASecondPayment(PaymentStatus status) {
        assertThat(status.blocksFurtherPayment()).isTrue();
    }

    @Test
    void onlyPendingReviewAwaitsAReviewer() {
        assertThat(Arrays.stream(PaymentStatus.values())
                .filter(PaymentStatus::awaitsReview))
                .containsExactly(PaymentStatus.PENDING_REVIEW);
    }
}
