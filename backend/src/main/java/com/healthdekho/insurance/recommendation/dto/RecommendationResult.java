package com.healthdekho.insurance.recommendation.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record RecommendationResult(Long recommendationRequestId, String modelName, String modelVersion,
                                  OffsetDateTime requestedAt, List<RecommendationView> recommendations) {}
