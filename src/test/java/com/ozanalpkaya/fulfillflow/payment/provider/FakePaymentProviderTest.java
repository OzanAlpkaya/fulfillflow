package com.ozanalpkaya.fulfillflow.payment.provider;

import com.ozanalpkaya.fulfillflow.payment.domain.PaymentAttemptOutcome;
import com.ozanalpkaya.fulfillflow.payment.domain.PaymentMethod;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FakePaymentProviderTest {

    private final FakePaymentProvider provider =
            new FakePaymentProvider(Duration.ZERO, 0.0);

    private AuthorizationRequest requestWith(String methodToken) {
        return new AuthorizationRequest(
                "PAY-00000001",
                UUID.randomUUID(),
                PaymentMethod.CARD,
                methodToken,
                new BigDecimal("120.00"),
                "TRY"
        );
    }

    @Test
    void anOrdinaryTokenIsAuthorized() {
        AuthorizationResult result = provider.authorize(requestWith("tok_ok_1"));

        assertThat(result.successful()).isTrue();
        assertThat(result.outcome())
                .isEqualTo(PaymentAttemptOutcome.AUTHORIZED);
        assertThat(result.providerReference()).isNotBlank();
    }

    @Test
    void aDeclineTokenIsDeclined() {
        AuthorizationResult result =
                provider.authorize(requestWith("tok_decline_1"));

        assertThat(result.outcome()).isEqualTo(PaymentAttemptOutcome.DECLINED);
        assertThat(result.providerCode()).isEqualTo("card_declined");
        assertThat(result.providerReference()).isNull();
    }

    @Test
    void aTimeoutTokenTimesOut() {
        AuthorizationResult result =
                provider.authorize(requestWith("tok_timeout_1"));

        assertThat(result.outcome()).isEqualTo(PaymentAttemptOutcome.TIMEOUT);
        assertThat(result.outcome().declinedByProvider())
                .as("an outage says nothing about the customer")
                .isFalse();
    }

    @Test
    void anErrorTokenReportsAProviderError() {
        AuthorizationResult result =
                provider.authorize(requestWith("tok_error_1"));

        assertThat(result.outcome()).isEqualTo(PaymentAttemptOutcome.ERROR);
        assertThat(result.outcome().declinedByProvider()).isFalse();
    }

    /**
     * The whole point of choosing outcomes by token: the same input always
     * produces the same result, so nothing built on this provider can flake.
     */
    @Test
    void theSameTokenAlwaysProducesTheSameOutcome() {
        for (int i = 0; i < 50; i++) {
            assertThat(provider.authorize(requestWith("tok_ok_1")).successful())
                    .isTrue();
            assertThat(provider.authorize(requestWith("tok_decline_1"))
                    .successful()).isFalse();
        }
    }

    @Test
    void aConfiguredFailureRateOfOneDeclinesEverything() {
        FakePaymentProvider alwaysFails =
                new FakePaymentProvider(Duration.ZERO, 1.0);

        assertThat(alwaysFails.authorize(requestWith("tok_ok_1")).outcome())
                .isEqualTo(PaymentAttemptOutcome.DECLINED);
    }

    @Test
    void captureSucceedsForAnAuthorizedPayment() {
        AuthorizationRequest request = requestWith("tok_ok_1");
        AuthorizationResult authorization = provider.authorize(request);

        AuthorizationResult capture = provider.capture(
                request,
                authorization.providerReference()
        );

        assertThat(capture.successful()).isTrue();
        assertThat(capture.providerReference())
                .isNotEqualTo(authorization.providerReference());
    }

    @Test
    void aCaptureFailureTokenFailsAtCaptureNotAuthorization() {
        AuthorizationRequest request = requestWith("tok_capture_fail_1");

        assertThat(provider.authorize(request).successful()).isTrue();
        assertThat(provider.capture(request, "ref").successful()).isFalse();
    }
}
