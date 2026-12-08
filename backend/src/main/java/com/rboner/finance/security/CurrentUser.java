package com.rboner.finance.security;

/**
 * The authenticated caller, resolved from the JWT for every request.
 */
public record CurrentUser(Long userId, String username, UserRole role, Long customerId) {

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public boolean owns(Long ownerCustomerId) {
        return customerId != null && customerId.equals(ownerCustomerId);
    }

    public boolean canAccessCustomer(Long ownerCustomerId) {
        return isAdmin() || owns(ownerCustomerId);
    }
}
