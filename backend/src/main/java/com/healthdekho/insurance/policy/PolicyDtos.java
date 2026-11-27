package com.healthdekho.insurance.policy;

import com.healthdekho.insurance.installment.PaymentStatus;
import com.healthdekho.insurance.product.PolicyType;
import com.healthdekho.insurance.product.PremiumFrequency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class PolicyDtos {

    private PolicyDtos() {}

    public record RegisterRequest(@NotBlank String productCode, @NotNull LocalDate startDate) {}

    public record RegistrationPreview(String customerName, LocalDate dateOfBirth, String phone, String productCode,
                                      String policyName, PolicyType policyType, int termMonths,
                                      LocalDate startDate, LocalDate maturityDate, PremiumFrequency premiumFrequency,
                                      BigDecimal premiumAmount, BigDecimal sumInsured, BigDecimal totalPremiumPayable,
                                      boolean eligible, String eligibilityMessage) {}

    public record PolicyView(String policyNumber, String customerName, LocalDate dateOfBirth,
                             String productCode, String policyName, PolicyType policyType, int termMonths,
                             LocalDate startDate, LocalDate maturityDate, PremiumFrequency premiumFrequency,
                             BigDecimal premiumAmount, BigDecimal sumInsured, BigDecimal totalPremiumPayable,
                             PolicyStatus status, BigDecimal totalPremiumPaid, BigDecimal remainingPremium) {}

    public record InstallmentView(Long installmentId, int installmentNumber, BigDecimal scheduledAmount,
                                  BigDecimal paidAmount, BigDecimal remainingAmount, LocalDate dueDate,
                                  LocalDate gracePeriodEndDate,
                                  PaymentStatus paymentStatus, List<PaymentView> paymentHistory) {}

    public record PaymentView(String transactionReference, LocalDate paymentDate, BigDecimal amountPaid,
                              BigDecimal penaltyAmount, String paymentMethod, OffsetDateTime createdAt) {}

    public record PageView<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}

    public record RegistrationResult(String policyNumber, String message, PolicyView policy) {}
}