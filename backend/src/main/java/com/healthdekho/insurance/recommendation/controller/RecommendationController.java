package com.healthdekho.insurance.recommendation.controller;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.healthdekho.insurance.recommendation.dto.RecommendationRequest;
import com.healthdekho.insurance.recommendation.dto.RecommendationResult;
import com.healthdekho.insurance.recommendation.service.RecommendationService;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @PostMapping
    public RecommendationResult recommend(Authentication authentication,
            @Valid @RequestBody RecommendationRequest request) {
        return recommendations.recommend(authentication.getName(), request);
    }
}