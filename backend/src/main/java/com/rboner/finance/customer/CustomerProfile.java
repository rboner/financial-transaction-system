package com.rboner.finance.customer;

import java.util.Locale;
import java.util.Objects;

/**
 * The editable contact details of a customer, normalized on construction: names trimmed, email lower-cased,
 * a blank phone stored as no phone. Grouping them keeps four adjacent strings out of every signature.
 */
public record CustomerProfile(String firstName, String lastName, String email, String phone) {

    public CustomerProfile {
        firstName = requireText(firstName, "firstName");
        lastName = requireText(lastName, "lastName");
        email = requireText(email, "email").toLowerCase(Locale.ROOT);
        phone = phone == null || phone.isBlank() ? null : phone.trim();
    }

    static CustomerProfile from(CustomerDtos.CreateCustomerRequest request) {
        return new CustomerProfile(request.firstName(), request.lastName(), request.email(), request.phone());
    }

    static CustomerProfile from(CustomerDtos.UpdateCustomerRequest request) {
        return new CustomerProfile(request.firstName(), request.lastName(), request.email(), request.phone());
    }

    /** Contact details are personal data and stay out of logs. */
    @Override
    public String toString() {
        return "CustomerProfile[***]";
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }
}
