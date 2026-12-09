package com.rboner.finance.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected Customer() {
    }

    public Customer(CustomerProfile profile, Instant now) {
        apply(profile);
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public boolean updateProfile(CustomerProfile profile, Instant now) {
        if (firstName.equals(profile.firstName()) && lastName.equals(profile.lastName())
                && email.equals(profile.email()) && Objects.equals(phone, profile.phone())) {
            return false;
        }
        apply(profile);
        this.updatedAt = Objects.requireNonNull(now);
        return true;
    }

    private void apply(CustomerProfile profile) {
        this.firstName = profile.firstName();
        this.lastName = profile.lastName();
        this.email = profile.email();
        this.phone = profile.phone();
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Names, email and phone are personal data and stay out of logs. */
    @Override
    public String toString() {
        return "Customer[" + id + "]";
    }
}
