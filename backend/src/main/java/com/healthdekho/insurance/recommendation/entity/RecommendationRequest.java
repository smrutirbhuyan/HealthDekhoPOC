package com.healthdekho.insurance.recommendation.entity;

import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.product.entity.PolicyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "ai_recommendation_request")
@Getter
@Setter
@NoArgsConstructor
public class RecommendationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "recommendation_request_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "insurance_goals", length = 2000)
    private String insuranceGoals;

    @Column(name = "preferred_term", length = 50)
    private String preferredTerm;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_policy_type", length = 30, columnDefinition = "VARCHAR(30)")
    private PolicyType preferredPolicyType;

    @Column(name = "calculated_age", nullable = false)
    private int calculatedAge;

    @Column(name = "model_name", length = 255)
    private String modelName;

    @Column(name = "model_version", length = 255)
    private String modelVersion;

    @Column(name = "prompt_version", nullable = false, length = 40)
    private String promptVersion = "rec-v1";

    @Column(name = "requested_at", nullable = false)
    private OffsetDateTime requestedAt;

    @PrePersist
    void onCreate() {
        requestedAt = OffsetDateTime.now();
    }
}
