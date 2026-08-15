package com.ozanalpkaya.fulfillflow.order.api;

import com.ozanalpkaya.fulfillflow.order.domain.Address;

public record AddressResponse(
        String line1,
        String city,
        String postalCode,
        String country
) {

    /** Null-safe: an order placed before Sprint 5 has no address at all. */
    public static AddressResponse from(Address address) {
        if (address == null) {
            return null;
        }

        return new AddressResponse(
                address.getLine1(),
                address.getCity(),
                address.getPostalCode(),
                address.getCountry()
        );
    }
}
