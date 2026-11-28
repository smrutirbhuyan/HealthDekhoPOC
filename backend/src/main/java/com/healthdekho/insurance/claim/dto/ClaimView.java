package com.healthdekho.insurance.claim.dto;

import com.healthdekho.insurance.claim.entity.ClaimStatus;
import com.healthdekho.insurance.claim.entity.DocumentStatus;
import com.healthdekho.insurance.claim.entity.PremiumComplianceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ClaimView(
        String claimNumber,
        String policyNumber,
        String customerName,
        LocalDate claimDate,
        BigDecimal claimAmount,
        String claimDescription,
        boolean documentsAttached,
        DocumentStatus documentStatus,
        PremiumComplianceStatus premiumComplianceStatus,
        String aiAssessmentSummary,
        ClaimStatus claimStatus,
        String decisionReason,
        String approverId,
        LocalDateTime decisionTimestamp,
        LocalDateTime createdAt) {}
