package com.ozanalpkaya.fulfillflow.payment.provider;

/**
 * A payment provider, as this module sees one.
 *
 * <p>The application service only ever talks to this interface, so swapping the
 * simulated provider for a real one is a matter of supplying another bean — the
 * strategy is chosen by configuration, never by a branch inside the service.
 *
 * <p>Implementations must not throw for a business outcome. A decline, a timeout
 * and a provider error are all {@link AuthorizationResult}s, which is what lets
 * the caller record every round trip as an attempt.
 */
public interface PaymentProvider {

    /** A stable name for this provider, recorded against attempts and logs. */
    String name();

    AuthorizationResult authorize(AuthorizationRequest request);

    /**
     * Takes the money that {@link #authorize} put on hold.
     *
     * @param providerReference what the authorization returned
     */
    AuthorizationResult capture(
            AuthorizationRequest request,
            String providerReference
    );
}
