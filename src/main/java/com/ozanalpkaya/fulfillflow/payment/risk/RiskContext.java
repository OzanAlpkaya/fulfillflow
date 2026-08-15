package com.ozanalpkaya.fulfillflow.payment.risk;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * The facts the heuristic scores, already gathered.
 *
 * <p>The scorer takes this rather than fetching anything itself, which is what
 * makes it a pure function: every rule can be exercised in a unit test by
 * handing it numbers, with no database and no Spring context.
 *
 * @param orderAmount        the server-computed order total
 * @param billingCountry     null when the order carries no billing address
 * @param shippingCountry    null when the order carries no shipping address
 * @param customerAge        how long the account has existed
 * @param ordersInWindow     orders the customer placed inside the velocity window
 * @param consecutiveDeclines declines in a row on this instrument, most recent first
 */
public record RiskContext(
        BigDecimal orderAmount,
        String billingCountry,
        String shippingCountry,
        Duration customerAge,
        long ordersInWindow,
        int consecutiveDeclines
) {
}
