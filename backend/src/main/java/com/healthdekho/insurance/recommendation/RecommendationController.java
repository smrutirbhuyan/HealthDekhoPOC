package com.healthdekho.insurance.recommendation;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @PostMapping
    public RecommendationDtos.RecommendationResult recommend(Authentication authentication,
            @Valid @RequestBody RecommendationDtos.RecommendationRequest request) {
        return recommendations.recommend(authentication.getName(), request);
    }
}