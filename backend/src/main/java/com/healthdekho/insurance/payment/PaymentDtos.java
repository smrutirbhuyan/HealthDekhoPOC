package com.healthdekho.insurance.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class PaymentDtos {

    private PaymentDtos() {}

    public record PaymentRequest(
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
            @NotEmpty List<@NotNull Long> installmentIds,
            @NotNull String paymentMethod) {}

    public record TransactionView(String transactionReference, Long installmentId, int installmentNumber,
                                  LocalDate paymentDate, BigDecimal amountPaid, BigDecimal penaltyAmount,
                                  String paymentMethod) {}

    public record PaymentResult(String policyNumber, BigDecimal paymentAmount, BigDecimal penaltyAmount,
                                String policyStatus,
                                List<TransactionView> transactions) {}
}