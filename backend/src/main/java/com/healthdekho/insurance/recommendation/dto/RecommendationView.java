package com.healthdekho.insurance.recommendation.dto;

import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import java.math.BigDecimal;

public record RecommendationView(Long recommendationItemId, String productCode, String policyName,
                                 PolicyType policyType, int termMonths, BigDecimal sumInsured,
                                 PremiumFrequency premiumFrequency, BigDecimal premiumAmount,
                                 String recommendationReason, String suitability) {}
