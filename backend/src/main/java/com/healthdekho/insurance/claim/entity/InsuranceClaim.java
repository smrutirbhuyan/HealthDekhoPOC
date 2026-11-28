package com.healthdekho.insurance.claim.entity;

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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;

@Entity
@Table(name = "insurance_claims")
@Getter
@Setter
@NoArgsConstructor
public class InsuranceClaim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "claim_id")
    private Long id;

    @Column(name = "claim_number", nullable = false, unique = true, length = 50)
    private String claimNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "policy_id", nullable = false)
    private CustomerPolicy policy;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "claim_date", nullable = false)
    private LocalDate claimDate;

    @Column(name = "claim_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal claimAmount;

    @Column(name = "claim_description", nullable = false, columnDefinition = "TEXT")
    private String claimDescription;

    @Column(name = "documents_attached")
    private boolean documentsAttached;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_status", length = 30)
    private DocumentStatus documentStatus = DocumentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "premium_compliance_status", length = 30)
    private PremiumComplianceStatus premiumComplianceStatus = PremiumComplianceStatus.PENDING;

    @Column(name = "ai_assessment_summary", columnDefinition = "TEXT")
    private String aiAssessmentSummary;

    @Enumerated(EnumType.STRING)
    @Column(name = "claim_status", length = 30)
    private ClaimStatus claimStatus = ClaimStatus.SUBMITTED;

    @Column(name = "decision_reason", columnDefinition = "TEXT")
    private String decisionReason;

    @Column(name = "approver_id", length = 100)
    private String approverId;

    @Column(name = "decision_timestamp")
    private LocalDateTime decisionTimestamp;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        if (claimNumber == null) {
            claimNumber = "CLM-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16)
                    .toUpperCase(java.util.Locale.ROOT);
        }
    }
}
