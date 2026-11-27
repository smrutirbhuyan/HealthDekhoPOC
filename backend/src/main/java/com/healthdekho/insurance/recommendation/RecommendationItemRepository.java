package com.healthdekho.insurance.recommendation;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecommendationItemRepository extends JpaRepository<RecommendationItem, Long> {

    List<RecommendationItem> findByRequest_IdOrderByRankOrderAsc(Long requestId);
}