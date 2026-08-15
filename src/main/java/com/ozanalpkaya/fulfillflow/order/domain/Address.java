package com.ozanalpkaya.fulfillflow.order.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Locale;
import java.util.Objects;

/**
 * A postal address on an order.
 *
 * <p>Added in Sprint 5 because the risk heuristic compares the billing and
 * shipping country. Every field is optional so the orders Sprint 3 wrote stay
 * valid; the country is the only part anything currently reads, and the mismatch
 * rule only fires when both addresses actually have one.
 *
 * <p>The country is normalised to upper case on the way in, matching the
 * {@code CHECK} constraints on the table, so {@code "tr"} and {@code "TR"} can
 * never look like a mismatch.
 */
@Embeddable
public class Address {

    @Column(length = 200)
    private String line1;

    @Column(length = 100)
    private String city;

    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Column(length = 2)
    private String country;

    protected Address() {
    }

    public Address(
            String line1,
            String city,
            String postalCode,
            String country
    ) {
        this.line1 = line1;
        this.city = city;
        this.postalCode = postalCode;
        this.country = normalise(country);
    }

    private static String normalise(String country) {
        if (country == null || country.isBlank()) {
            return null;
        }

        return country.trim().toUpperCase(Locale.ROOT);
    }

    public boolean hasCountry() {
        return country != null;
    }

    public String getLine1() {
        return line1;
    }

    public String getCity() {
        return city;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountry() {
        return country;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }

        if (!(other instanceof Address address)) {
            return false;
        }

        return Objects.equals(line1, address.line1)
                && Objects.equals(city, address.city)
                && Objects.equals(postalCode, address.postalCode)
                && Objects.equals(country, address.country);
    }

    @Override
    public int hashCode() {
        return Objects.hash(line1, city, postalCode, country);
    }
}
