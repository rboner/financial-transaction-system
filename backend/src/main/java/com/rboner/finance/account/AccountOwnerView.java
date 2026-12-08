package com.rboner.finance.account;

import com.rboner.finance.common.money.CurrencyCode;

public record AccountOwnerView(String accountNumber, CurrencyCode currency, AccountStatus status, String firstName,
                               String lastName) {
}
