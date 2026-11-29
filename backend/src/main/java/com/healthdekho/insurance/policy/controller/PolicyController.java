package com.healthdekho.insurance.policy.controller;

import com.healthdekho.insurance.policy.dto.InstallmentView;
import com.healthdekho.insurance.policy.dto.PageView;
import com.healthdekho.insurance.policy.dto.PolicyView;
import com.healthdekho.insurance.policy.dto.RegisterRequest;
import com.healthdekho.insurance.policy.dto.RegistrationPreview;
import com.healthdekho.insurance.policy.dto.RegistrationResult;
import com.healthdekho.insurance.policy.service.PolicyService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyService policies;

    public PolicyController(PolicyService policies) {
        this.policies = policies;
    }

    @GetMapping("/mine")
    public List<PolicyView> mine(Authentication authentication) {
        return policies.mine(authentication.getName());
    }

    @GetMapping("/registration-preview")
    public RegistrationPreview preview(Authentication authentication, @RequestParam String productCode,
                                       @RequestParam(required = false) LocalDate startDate) {
        return policies.preview(authentication.getName(), productCode, startDate);
    }

    @PostMapping
    public RegistrationResult register(Authentication authentication, @Valid @RequestBody RegisterRequest request) {
        return policies.register(authentication.getName(), request);
    }

    @GetMapping("/search")
    public PageView<PolicyView> search(Authentication authentication,
                                       @RequestParam(required = false) String policyNumber,
                                       @RequestParam(required = false) String customerName,
                                       @RequestParam(required = false) LocalDate dateOfBirth,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        boolean operator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OPERATOR"));
        return policies.search(authentication.getName(), operator, policyNumber, customerName,
                dateOfBirth, page, size);
    }

    @GetMapping("/{policyNumber}")
    public PolicyView get(Authentication authentication, @PathVariable String policyNumber) {
        return policies.findVisible(policyNumber, authentication);
    }

    @GetMapping("/{policyNumber}/installments")
    public List<InstallmentView> installments(Authentication authentication, @PathVariable String policyNumber) {
        return policies.installmentViews(policyNumber, authentication);
    }
}
