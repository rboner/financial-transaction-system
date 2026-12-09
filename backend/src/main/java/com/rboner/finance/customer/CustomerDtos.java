package com.rboner.finance.customer;

import com.rboner.finance.common.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class CustomerDtos {

    private static final String PHONE_PATTERN = "^\\+?[0-9 ]{7,20}$";
    private static final String USERNAME_PATTERN = "^[A-Za-z0-9._-]{3,50}$";

    private CustomerDtos() {
    }

    public record CreateCustomerRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String email,
            @Pattern(regexp = PHONE_PATTERN, message = "{finance.validation.phone}") String phone,
            @NotBlank @Pattern(regexp = USERNAME_PATTERN, message = "{finance.validation.username}") String username,
            @NotBlank @Size(min = 8, max = 100, message = "{finance.validation.lengthBetween}") @MaxUtf8Bytes(72)
            String password) {

        /** Keeps the password and personal data out of anything that logs the request. */
        @Override
        public String toString() {
            return "CreateCustomerRequest[username=" + username + ", password=***]";
        }
    }

    public record UpdateCustomerRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String email,
            @Pattern(regexp = PHONE_PATTERN, message = "{finance.validation.phone}") String phone) {
    }

    public record CustomerResponse(Long id, String firstName, String lastName, String email, String phone,
                                   Instant createdAt, Instant updatedAt) {

        static CustomerResponse from(Customer customer) {
            return new CustomerResponse(customer.getId(), customer.getFirstName(), customer.getLastName(),
                    customer.getEmail(), customer.getPhone(), customer.getCreatedAt(), customer.getUpdatedAt());
        }
    }
}
