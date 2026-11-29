package com.healthdekho.insurance.policy.service;

import com.healthdekho.insurance.product.entity.PremiumFrequency;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
public class PolicyScheduleCalculator {

    public Schedule calculate(
            LocalDate startDate, int termMonths, PremiumFrequency frequency, BigDecimal premiumAmount) {
        if (startDate == null || termMonths <= 0 || frequency == null
                || premiumAmount == null || premiumAmount.signum() <= 0
                || termMonths % frequency.intervalMonths() != 0) {
            throw new IllegalArgumentException("Policy term, frequency, start date, and premium must be valid");
        }

        int installmentCount = termMonths / frequency.intervalMonths();
        BigDecimal installmentAmount = premiumAmount.setScale(2, RoundingMode.UNNECESSARY);
        List<InstallmentPlan> installments = IntStream.rangeClosed(1, installmentCount)
                .mapToObj(number -> {
                    LocalDate dueDate = startDate.plusMonths((long) (number - 1) * frequency.intervalMonths());
                    return new InstallmentPlan(number, dueDate, dueDate.plusMonths(1), installmentAmount);
                })
                .toList();

        return new Schedule(
                startDate.plusMonths(termMonths).minusDays(1),
                installmentAmount.multiply(BigDecimal.valueOf(installmentCount)).setScale(2),
                installments);
    }

    public record Schedule(LocalDate maturityDate, BigDecimal totalPremium, List<InstallmentPlan> installments) {}

    public record InstallmentPlan(int number, LocalDate dueDate, LocalDate gracePeriodEndDate, BigDecimal amount) {}
}
