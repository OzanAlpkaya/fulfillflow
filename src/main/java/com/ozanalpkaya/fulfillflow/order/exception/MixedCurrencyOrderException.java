package com.ozanalpkaya.fulfillflow.order.exception;

/**
 * An order total can only be summed in a single currency, so every line has to
 * agree with the currency the order was opened in.
 */
public class MixedCurrencyOrderException extends RuntimeException {

    public MixedCurrencyOrderException(
            String orderCurrency,
            String lineCurrency,
            String sku
    ) {
        super("Order is in %s but %s is priced in %s"
                .formatted(orderCurrency, sku, lineCurrency));
    }
}
