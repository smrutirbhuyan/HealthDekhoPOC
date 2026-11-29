package com.healthdekho.insurance.security.service;

import com.healthdekho.insurance.customer.entity.CustomerStatus;
import com.healthdekho.insurance.customer.repository.CustomerRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CustomerUserDetailsService implements UserDetailsService {

    private final CustomerRepository customers;
    private final PasswordEncoder passwordEncoder;
    private final String operatorEmail;
    private final String operatorPassword;

    public CustomerUserDetailsService(
            CustomerRepository customers,
            PasswordEncoder passwordEncoder,
            @Value("${app.operator.email:}") String operatorEmail,
            @Value("${app.operator.password:}") String operatorPassword) {
        this.customers = customers;
        this.passwordEncoder = passwordEncoder;
        this.operatorEmail = operatorEmail;
        this.operatorPassword = operatorPassword;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalizedEmail = username.toLowerCase(Locale.ROOT);
        return customers.findByEmailIgnoreCase(normalizedEmail)
                .map(customer -> User.withUsername(customer.getEmail())
                        .password(customer.getPasswordHash())
                        .roles("CUSTOMER")
                        .disabled(customer.getStatus() != CustomerStatus.ACTIVE)
                        .build())
                .orElseGet(() -> operatorUser(normalizedEmail));
    }

    private UserDetails operatorUser(String username) {
        if (!operatorEmail.isBlank() && !operatorPassword.isBlank()
                && operatorEmail.equalsIgnoreCase(username)) {
            return User.withUsername(operatorEmail)
                    .password(passwordEncoder.encode(operatorPassword))
                    .roles("OPERATOR")
                    .build();
        }
        throw new UsernameNotFoundException("Account not found");
    }
}
