package com.rboner.finance.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AppUser() {
    }

    private AppUser(String username, String passwordHash, UserRole role, Long customerId, Instant createdAt) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.customerId = customerId;
        this.createdAt = createdAt;
    }

    public static AppUser admin(String username, String passwordHash, Instant now) {
        return new AppUser(username, passwordHash, UserRole.ADMIN, null, now);
    }

    public static AppUser customer(String username, String passwordHash, Long customerId, Instant now) {
        return new AppUser(username, passwordHash, UserRole.CUSTOMER, customerId, now);
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getCustomerId() {
        return customerId;
    }

    /** The password hash never appears in logs. */
    @Override
    public String toString() {
        return "AppUser[" + id + ", " + username + ", " + role + "]";
    }
}
