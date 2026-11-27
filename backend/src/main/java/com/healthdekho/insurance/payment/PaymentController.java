package com.healthdekho.insurance.payment;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/policies/{policyNumber}/payments")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping
    public PaymentDtos.PaymentResult pay(Authentication authentication, @PathVariable String policyNumber,
                                         @Valid @RequestBody PaymentDtos.PaymentRequest request) {
        return payments.pay(policyNumber, request, authentication);
    }
}