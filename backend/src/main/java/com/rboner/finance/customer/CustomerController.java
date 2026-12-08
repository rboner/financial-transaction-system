package com.rboner.finance.customer;

import com.rboner.finance.common.web.PageRequests;
import com.rboner.finance.common.web.PageResponse;
import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import com.rboner.finance.customer.CustomerDtos.CustomerResponse;
import com.rboner.finance.customer.CustomerDtos.UpdateCustomerRequest;
import com.rboner.finance.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers")
public class CustomerController {

    private static final Map<String, String> SORTABLE = Map.of(
            "createdAt", "createdAt",
            "lastName", "lastName",
            "email", "email");

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a customer with login credentials (admin)")
    public CustomerResponse create(CurrentUser user, @Valid @RequestBody CreateCustomerRequest request) {
        return customerService.create(user, request);
    }

    @GetMapping
    @Operation(summary = "List customers, optionally filtered by name or email (admin)")
    public PageResponse<CustomerResponse> list(CurrentUser user,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(defaultValue = "createdAt") String sort,
                                               @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        return customerService.list(user, q, PageRequests.of(page, size, sort, direction, SORTABLE));
    }

    @GetMapping("/me")
    @Operation(summary = "The customer profile of the authenticated user")
    public CustomerResponse me(CurrentUser user) {
        return customerService.me(user);
    }

    @GetMapping("/{customerId}")
    @Operation(summary = "Get a customer (admin or the customer)")
    public CustomerResponse get(CurrentUser user, @PathVariable Long customerId) {
        return customerService.get(user, customerId);
    }

    @PutMapping("/{customerId}")
    @Operation(summary = "Update a customer profile (admin or the customer)")
    public CustomerResponse update(CurrentUser user, @PathVariable Long customerId,
                                   @Valid @RequestBody UpdateCustomerRequest request) {
        return customerService.update(user, customerId, request);
    }
}
