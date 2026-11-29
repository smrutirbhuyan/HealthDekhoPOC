package com.healthdekho.insurance.policy.dto;

import com.healthdekho.insurance.installment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record InstallmentView(Long installmentId, int installmentNumber, BigDecimal scheduledAmount,
                              BigDecimal paidAmount, BigDecimal remainingAmount, LocalDate dueDate,
                              LocalDate gracePeriodEndDate,
                              PaymentStatus paymentStatus, List<PaymentView> paymentHistory) {}
