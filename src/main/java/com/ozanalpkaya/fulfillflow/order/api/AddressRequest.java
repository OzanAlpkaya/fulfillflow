package com.ozanalpkaya.fulfillflow.order.api;

import com.ozanalpkaya.fulfillflow.order.domain.Address;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * An optional address on a new order. Sprint 3 did not collect one, so the whole
 * block stays optional — but a country that is present has to be a two-letter
 * ISO-3166 code, since the risk heuristic compares billing against shipping.
 */
public record AddressRequest(

        @Size(max = 200)
        String line1,

        @Size(max = 100)
        String city,

        @Size(max = 20)
        String postalCode,

        @Pattern(
                regexp = "^[A-Za-z]{2}$",
                message = "must be a two-letter ISO 3166-1 country code"
        )
        String country

) {

    public Address toAddress() {
        return new Address(line1, city, postalCode, country);
    }

    /** Null-safe, because the whole block is optional. */
    public static Address toAddressOrNull(AddressRequest request) {
        return request == null ? null : request.toAddress();
    }
}
