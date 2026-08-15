package com.ozanalpkaya.fulfillflow.payment.provider;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A stand-in for a real payment provider.
 *
 * <p><strong>Outcomes are chosen by the method token, not at random.</strong>
 * A token prefixed {@code tok_decline}, {@code tok_timeout} or {@code tok_error}
 * always produces that outcome, so an integration test can drive the failure
 * path without a mock and without flaking. Anything else is authorized.
 *
 * <p>The random failure rate exists for demos and defaults to zero, which is
 * what keeps the test suite deterministic — a provider that fails one call in
 * twenty would make every test in this module intermittently red.
 */
@Component
public class FakePaymentProvider implements PaymentProvider {

    public static final String DECLINE_TOKEN_PREFIX = "tok_decline";
    public static final String TIMEOUT_TOKEN_PREFIX = "tok_timeout";
    public static final String ERROR_TOKEN_PREFIX = "tok_error";
    public static final String CAPTURE_FAILURE_TOKEN_PREFIX = "tok_capture_fail";

    private static final Logger log =
            LoggerFactory.getLogger(FakePaymentProvider.class);

    private final Duration latency;
    private final double failureRate;

    public FakePaymentProvider(
            @Value("${fulfillflow.payment.provider.latency:PT0S}")
            Duration latency,
            @Value("${fulfillflow.payment.provider.failure-rate:0.0}")
            double failureRate
    ) {
        this.latency = latency;
        this.failureRate = failureRate;
    }

    @Override
    public String name() {
        return "fake";
    }

    @Override
    public AuthorizationResult authorize(AuthorizationRequest request) {
        simulateLatency();

        String token = request.methodToken();

        if (token.startsWith(TIMEOUT_TOKEN_PREFIX)) {
            log.info(
                    "Simulated provider timeout for payment {}",
                    request.paymentReference()
            );

            return AuthorizationResult.timedOut(
                    "Provider did not respond in time"
            );
        }

        if (token.startsWith(ERROR_TOKEN_PREFIX)) {
            return AuthorizationResult.error(
                    "provider_error",
                    "Provider returned an unexpected error"
            );
        }

        if (token.startsWith(DECLINE_TOKEN_PREFIX) || randomlyFails()) {
            return AuthorizationResult.declined(
                    "card_declined",
                    "The payment method was declined"
            );
        }

        return AuthorizationResult.authorized(referenceFor(request, "auth"));
    }

    @Override
    public AuthorizationResult capture(
            AuthorizationRequest request,
            String providerReference
    ) {
        simulateLatency();

        if (request.methodToken().startsWith(CAPTURE_FAILURE_TOKEN_PREFIX)) {
            return AuthorizationResult.declined(
                    "capture_failed",
                    "The authorization could not be captured"
            );
        }

        return AuthorizationResult.authorized(referenceFor(request, "cap"));
    }

    private boolean randomlyFails() {
        return failureRate > 0
                && ThreadLocalRandom.current().nextDouble() < failureRate;
    }

    /**
     * Models a slow provider. Only ever runs when the latency is configured
     * above zero, which no test does.
     */
    private void simulateLatency() {
        if (latency.isZero() || latency.isNegative()) {
            return;
        }

        try {
            Thread.sleep(latency);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private String referenceFor(AuthorizationRequest request, String kind) {
        return "%s_%s_%s".formatted(
                name(),
                kind,
                request.paymentReference()
        );
    }
}
