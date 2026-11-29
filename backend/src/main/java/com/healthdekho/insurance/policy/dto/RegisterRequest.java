package com.healthdekho.insurance.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record RegisterRequest(@NotBlank String productCode, @NotNull LocalDate startDate) {}
