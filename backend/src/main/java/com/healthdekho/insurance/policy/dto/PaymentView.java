package com.healthdekho.insurance.policy.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record PaymentView(String transactionReference, LocalDate paymentDate, BigDecimal amountPaid,
                          BigDecimal penaltyAmount, String paymentMethod, OffsetDateTime createdAt) {}
