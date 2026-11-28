package com.healthdekho.insurance.customer.service;

import com.healthdekho.insurance.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.repository.CustomerRepository;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    public Customer requireByEmail(String email) {
        return customers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Customer profile was not found"));
    }

}