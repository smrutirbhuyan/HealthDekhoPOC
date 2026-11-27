package com.healthdekho.insurance.claim;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ClaimDtos {

    private ClaimDtos() {}

    public record SubmitClaimRequest(
            @NotBlank String policyNumber,
            @NotNull @PastOrPresent LocalDate claimDate,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 13, fraction = 2) BigDecimal claimAmount,
            @NotBlank @Size(max = 4000) String claimDescription,
            boolean documentsAttached) {}

    public record ReviewClaimRequest(
            @NotNull DocumentStatus documentStatus,
            @NotBlank String decision,
            @Size(max = 2000) String decisionReason) {}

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
}
