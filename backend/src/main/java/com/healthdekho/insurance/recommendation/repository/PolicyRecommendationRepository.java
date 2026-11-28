package com.healthdekho.insurance.recommendation.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.healthdekho.insurance.recommendation.entity.PolicyRecommendation;

public interface PolicyRecommendationRepository extends JpaRepository<PolicyRecommendation, Long> {}
