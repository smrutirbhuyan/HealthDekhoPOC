package com.healthdekho.insurance.payment.dto;

import java.math.BigDecimal;
import java.util.List;

public record PaymentResult(String policyNumber, BigDecimal paymentAmount, BigDecimal penaltyAmount,
                            String policyStatus,
                            List<TransactionView> transactions) {}
