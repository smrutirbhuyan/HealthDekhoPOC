package com.healthdekho.insurance.policy.dto;

import com.healthdekho.insurance.policy.entity.PolicyStatus;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PolicyView(String policyNumber, String customerName, LocalDate dateOfBirth,
                         String productCode, String policyName, PolicyType policyType, int termMonths,
                         LocalDate startDate, LocalDate maturityDate, PremiumFrequency premiumFrequency,
                         BigDecimal premiumAmount, BigDecimal sumInsured, BigDecimal totalPremiumPayable,
                         PolicyStatus status, BigDecimal totalPremiumPaid, BigDecimal remainingPremium) {}
