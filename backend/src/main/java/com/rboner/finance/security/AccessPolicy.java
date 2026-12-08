package com.rboner.finance.security;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import org.springframework.stereotype.Component;

@Component
public class AccessPolicy {

    public void requireAdmin(CurrentUser user) {
        if (!user.isAdmin()) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    public void requireCustomerAccess(CurrentUser user, Long customerId) {
        if (!user.canAccessCustomer(customerId)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }
}
