package com.rboner.finance.customer;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.web.PageResponse;
import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import com.rboner.finance.customer.CustomerDtos.CustomerResponse;
import com.rboner.finance.customer.CustomerDtos.UpdateCustomerRequest;
import com.rboner.finance.security.AccessPolicy;
import com.rboner.finance.security.AppUser;
import com.rboner.finance.security.AppUserRepository;
import com.rboner.finance.security.CurrentUser;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class CustomerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);
    private static final String UNIQUE_VIOLATION = "23505";

    private final CustomerRepository customers;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AccessPolicy accessPolicy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public CustomerService(CustomerRepository customers, AppUserRepository users, PasswordEncoder passwordEncoder,
                           AccessPolicy accessPolicy, ApplicationEventPublisher events, Clock clock) {
        this.customers = customers;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.accessPolicy = accessPolicy;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public CustomerResponse create(CurrentUser actor, CreateCustomerRequest request) {
        accessPolicy.requireAdmin(actor);
        CustomerProfile profile = CustomerProfile.from(request);
        if (customers.existsByEmailIgnoreCase(profile.email())) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        if (users.existsByUsernameIgnoreCase(request.username())) {
            throw new ApiException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }
        Instant now = clock.instant();
        Customer customer = saveUnique(() -> customers.saveAndFlush(new Customer(profile, now)),
                ErrorCode.EMAIL_ALREADY_EXISTS);
        String passwordHash = passwordEncoder.encode(request.password());
        saveUnique(() -> users.saveAndFlush(AppUser.customer(request.username(), passwordHash, customer.getId(), now)),
                ErrorCode.USERNAME_ALREADY_EXISTS);
        events.publishEvent(new CustomerRegistered(customer.getId(), actor.userId(), now));
        log.info("Customer {} created by user {}", customer.getId(), actor.userId());
        return CustomerResponse.from(customer);
    }

    @Transactional
    public CustomerResponse update(CurrentUser actor, Long customerId, UpdateCustomerRequest request) {
        accessPolicy.requireCustomerAccess(actor, customerId);
        Customer customer = findCustomer(customerId);
        CustomerProfile profile = CustomerProfile.from(request);
        if (customers.existsByEmailIgnoreCaseAndIdNot(profile.email(), customerId)) {
            throw new ApiException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Instant now = clock.instant();
        customer.updateProfile(profile, now);
        saveUnique(() -> customers.saveAndFlush(customer), ErrorCode.EMAIL_ALREADY_EXISTS);
        events.publishEvent(new CustomerProfileUpdated(customerId, actor.userId(), now));
        return CustomerResponse.from(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(CurrentUser actor, Long customerId) {
        accessPolicy.requireCustomerAccess(actor, customerId);
        return CustomerResponse.from(findCustomer(customerId));
    }

    @Transactional(readOnly = true)
    public CustomerResponse me(CurrentUser actor) {
        if (actor.customerId() == null) {
            throw new ApiException(ErrorCode.CUSTOMER_NOT_FOUND, "The authenticated user has no customer profile");
        }
        return CustomerResponse.from(findCustomer(actor.customerId()));
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> list(CurrentUser actor, String query, Pageable pageable) {
        accessPolicy.requireAdmin(actor);
        Page<Customer> page = StringUtils.hasText(query)
                ? customers.search("%" + query.trim().toLowerCase(Locale.ROOT) + "%", pageable)
                : customers.findAll(pageable);
        return PageResponse.of(page, CustomerResponse::from);
    }

    private Customer findCustomer(Long customerId) {
        return customers.findById(customerId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.CUSTOMER_NOT_FOUND, customerId));
    }

    /** The pre-checks answer the common case; the unique index decides when two requests race past them. */
    private static <T> T saveUnique(Supplier<T> save, ErrorCode conflict) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException violation) {
            if (violation.getMostSpecificCause() instanceof SQLException sql
                    && UNIQUE_VIOLATION.equals(sql.getSQLState())) {
                throw new ApiException(conflict);
            }
            throw violation;
        }
    }
}
