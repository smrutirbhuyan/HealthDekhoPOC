package com.healthdekho.insurance.claim.dto;

import com.healthdekho.insurance.claim.entity.DocumentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewClaimRequest(
        @NotNull DocumentStatus documentStatus,
        @NotBlank String decision,
        @Size(max = 2000) String decisionReason) {}
