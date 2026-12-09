package com.rboner.finance.customer;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            select c from Customer c
            where lower(concat(c.firstName, ' ', c.lastName)) like lower(:pattern)
               or lower(c.email) like lower(:pattern)
            """)
    Page<Customer> search(@Param("pattern") String pattern, Pageable pageable);
}
