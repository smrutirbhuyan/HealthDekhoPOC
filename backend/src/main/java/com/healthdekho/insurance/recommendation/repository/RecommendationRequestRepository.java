package com.healthdekho.insurance.recommendation.repository;

import com.healthdekho.insurance.recommendation.entity.RecommendationRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationRequestRepository extends JpaRepository<RecommendationRequest, Long> {}
