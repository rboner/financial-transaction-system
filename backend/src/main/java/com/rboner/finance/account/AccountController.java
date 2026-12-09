package com.rboner.finance.account;

import com.rboner.finance.account.AccountDtos.AccountLookupResponse;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountDtos.ChangeStatusRequest;
import com.rboner.finance.account.AccountDtos.OpenAccountRequest;
import com.rboner.finance.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Accounts")
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping("/customers/{customerId}/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Open an account for a customer")
    public AccountResponse open(CurrentUser user, @PathVariable Long customerId,
                                @Valid @RequestBody OpenAccountRequest request) {
        return accountService.open(user, customerId, request);
    }

    @GetMapping("/customers/{customerId}/accounts")
    @Operation(summary = "List the accounts of a customer")
    public List<AccountResponse> list(CurrentUser user, @PathVariable Long customerId) {
        return accountService.listForCustomer(user, customerId);
    }

    @GetMapping("/accounts/{accountId}")
    @Operation(summary = "Account details with the current balance")
    public AccountResponse get(CurrentUser user, @PathVariable Long accountId) {
        return accountService.get(user, accountId);
    }

    @PatchMapping("/accounts/{accountId}/status")
    @Operation(summary = "Activate or deactivate an account (admin)")
    public AccountResponse changeStatus(CurrentUser user, @PathVariable Long accountId,
                                        @Valid @RequestBody ChangeStatusRequest request) {
        return accountService.changeStatus(user, accountId, request.status());
    }

    @GetMapping("/accounts/lookup")
    @Operation(summary = "Find a transfer recipient by account number; the owner name is masked")
    public AccountLookupResponse lookup(
            @RequestParam @Pattern(regexp = "^[0-9]{10}$", message = "{finance.validation.accountNumber}")
            String accountNumber) {
        return accountService.lookup(accountNumber);
    }
}
