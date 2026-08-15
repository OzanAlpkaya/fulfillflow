package com.ozanalpkaya.fulfillflow.payment.domain;

import com.ozanalpkaya.fulfillflow.payment.exception.InvalidPaymentStatusTransitionException;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class PaymentTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID CUSTOMER_ID = UUID.randomUUID();

    private Payment payment() {
        return Payment.create(
                "PAY-00000001",
                ORDER_ID,
                CUSTOMER_ID,
                PaymentMethod.CARD,
                "tok_ok_1",
                new BigDecimal("120.00"),
                "TRY"
        );
    }

    @Test
    void aNewPaymentStartsPendingWithNoAttempts() {
        Payment payment = payment();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING);
        assertThat(payment.getAttempts()).isEmpty();
        assertThat(payment.getAuthorizedAt()).isNull();
        assertThat(payment.getCapturedAt()).isNull();
    }

    @Test
    void attemptsAreNumberedFromOneInOrder() {
        Payment payment = payment();

        payment.recordAttempt(
                PaymentAttemptOutcome.DECLINED, null, "card_declined", "no"
        );
        payment.recordAttempt(
                PaymentAttemptOutcome.AUTHORIZED, "ref-1", "approved", "ok"
        );

        assertThat(payment.getAttempts())
                .extracting(PaymentAttempt::getAttemptNo)
                .containsExactly(1, 2);
    }

    @Test
    void anAttemptCopiesTheCustomerAndInstrumentFromThePayment() {
        Payment payment = payment();

        PaymentAttempt attempt = payment.recordAttempt(
                PaymentAttemptOutcome.AUTHORIZED, "ref-1", "approved", "ok"
        );

        assertThat(attempt.getCustomerId()).isEqualTo(CUSTOMER_ID);
        assertThat(attempt.getMethodToken()).isEqualTo("tok_ok_1");
    }

    @Test
    void recordingAnAttemptDoesNotChangeTheStatus() {
        Payment payment = payment();

        payment.recordAttempt(
                PaymentAttemptOutcome.DECLINED, null, "card_declined", "no"
        );

        assertThat(payment.getStatus())
                .as("an attempt is evidence, not a decision")
                .isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void authorizingThenCapturingStampsBothTimes() {
        Payment payment = payment();

        payment.authorize();
        payment.capture();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(payment.getAuthorizedAt()).isNotNull();
        assertThat(payment.getCapturedAt()).isNotNull();
    }

    @Test
    void failingRecordsWhenAndWhy() {
        Payment payment = payment();

        payment.fail("Authorization failed: declined");

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(payment.getFailedAt()).isNotNull();
        assertThat(payment.getFailureReason())
                .isEqualTo("Authorization failed: declined");
    }

    @Test
    void aPaymentCannotBeCapturedBeforeItIsAuthorized() {
        Payment payment = payment();

        assertThatExceptionOfType(InvalidPaymentStatusTransitionException.class)
                .isThrownBy(payment::capture);
    }

    @Test
    void aFailedPaymentCannotBeRevived() {
        Payment payment = payment();

        payment.fail("declined");

        assertThatExceptionOfType(InvalidPaymentStatusTransitionException.class)
                .isThrownBy(payment::authorize);
    }

    @Test
    void aHeldPaymentIsReleasedByAuthorizingIt() {
        Payment payment = payment();

        payment.holdForReview();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PENDING_REVIEW);

        payment.authorize();

        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    }

    @Test
    void theAttemptListCannotBeModifiedFromOutside() {
        Payment payment = payment();

        assertThat(payment.getAttempts().getClass().getName())
                .contains("Unmodifiable");
    }
}
