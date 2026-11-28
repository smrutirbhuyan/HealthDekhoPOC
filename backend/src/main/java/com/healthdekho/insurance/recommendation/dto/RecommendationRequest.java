package com.healthdekho.insurance.recommendation.dto;

import com.healthdekho.insurance.product.entity.PolicyType;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record RecommendationRequest(@PastOrPresent LocalDate dateOfBirth,
                                    @Size(max = 500) String insuranceGoals,
                                    @Size(max = 50) String preferredTerm,
                                    PolicyType preferredPolicyType) {}
