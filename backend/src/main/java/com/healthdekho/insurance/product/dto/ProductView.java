package com.healthdekho.insurance.product.dto;

import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import java.math.BigDecimal;

public record ProductView(String productCode, String policyName, PolicyType policyType, int termMonths,
                          BigDecimal sumInsured, PremiumFrequency premiumFrequency,
                          BigDecimal premiumAmount, boolean eligible, int minEntryAge, int maxEntryAge) {}
