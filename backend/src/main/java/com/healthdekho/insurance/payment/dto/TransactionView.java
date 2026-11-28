package com.healthdekho.insurance.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionView(String transactionReference, Long installmentId, int installmentNumber,
                              LocalDate paymentDate, BigDecimal amountPaid, BigDecimal penaltyAmount,
                              String paymentMethod) {}
