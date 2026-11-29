package com.healthdekho.insurance.payment.controller;

import com.healthdekho.insurance.payment.dto.PaymentRequest;
import com.healthdekho.insurance.payment.dto.PaymentResult;
import com.healthdekho.insurance.payment.service.PaymentService;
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
    public PaymentResult pay(Authentication authentication, @PathVariable String policyNumber,
                                         @Valid @RequestBody PaymentRequest request) {
        return payments.pay(policyNumber, request, authentication);
    }
}
