package com.healthdekho.insurance.recommendation.repository;

import com.healthdekho.insurance.recommendation.entity.RecommendationItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationItemRepository extends JpaRepository<RecommendationItem, Long> {}
