package com.rboner.finance.customer;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import com.rboner.finance.customer.CustomerDtos.CustomerResponse;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

class CustomerSearchIntegrationTest extends IntegrationTest {

    @Autowired
    CustomerService customers;

    @Test
    void searchFindsTurkishNamesTypedWithACapitalDottedI() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String username = "user_" + suffix;
        CustomerResponse created = customers.create(data.admin(), new CreateCustomerRequest(
                "İnci", "Arslan " + suffix, username + "@example.com", null, username, TestData.PASSWORD));

        for (String query : new String[]{"İnci Arslan " + suffix, "İNCİ ARSLAN " + suffix, "inci arslan " + suffix}) {
            assertThat(customers.list(data.admin(), query, PageRequest.of(0, 10)).content())
                    .as(query).extracting(CustomerResponse::id).containsExactly(created.id());
        }
    }
}
