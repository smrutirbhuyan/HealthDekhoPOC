package com.healthdekho.insurance.recommendation;

import com.healthdekho.insurance.product.PolicyType;
import com.healthdekho.insurance.product.PremiumFrequency;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class RecommendationDtos {

    private RecommendationDtos() {}

    public record RecommendationRequest(@PastOrPresent LocalDate dateOfBirth,
                                        @Size(max = 2000) String insuranceGoals,
                                        @Size(max = 50) String preferredTerm,
                                        PolicyType preferredPolicyType) {}

    public record RecommendationView(Long recommendationItemId, String productCode, String policyName,
                                     PolicyType policyType, int termMonths, BigDecimal sumInsured,
                                     PremiumFrequency premiumFrequency, BigDecimal premiumAmount,
                                     String recommendationReason, String suitability) {}

    public record RecommendationResult(Long recommendationRequestId, String modelName, String modelVersion,
                                      OffsetDateTime requestedAt, List<RecommendationView> recommendations) {}
}