package com.rboner.finance.account;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.security.CurrentUser;
import org.springframework.stereotype.Component;

@Component
public class AccountAccess {

    /**
     * Admins see every account. Customers see only their own; system accounts are internal.
     */
    public boolean canRead(CurrentUser user, Account account) {
        return user.isAdmin() || (!account.isSystem() && user.owns(account.getCustomerId()));
    }

    public void requireReadable(CurrentUser user, Account account) {
        if (!canRead(user, account)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    /**
     * Money may be moved out of (or deposited into) an account only by its owner or an admin.
     */
    public void requireOperable(CurrentUser user, Account account) {
        if (account.isSystem()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "System accounts cannot be operated directly");
        }
        requireReadable(user, account);
    }
}
