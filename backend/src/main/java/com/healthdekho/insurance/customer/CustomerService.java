package com.healthdekho.insurance.customer;

import com.healthdekho.insurance.common.ApiException;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customers, PasswordEncoder passwordEncoder) {
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
    }

    public Customer requireByEmail(String email) {
        return customers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.notFound("Customer profile was not found"));
    }

    @Transactional
    public Customer register(CustomerRegistrationRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (customers.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }

        Customer customer = new Customer();
        customer.setEmail(email);
        customer.setPasswordHash(passwordEncoder.encode(request.password()));
        customer.setFullName(request.fullName().trim());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setPhone(request.phone().trim());
        return customers.save(customer);
    }
}