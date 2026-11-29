package com.healthdekho.insurance.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.healthdekho.insurance.product.entity.PremiumFrequency;
import com.healthdekho.insurance.policy.service.PolicyScheduleCalculator;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PolicyScheduleCalculatorTest {

    private final PolicyScheduleCalculator calculator = new PolicyScheduleCalculator();

    @Test
    void calculatesMonthlyPolicyMaturityTotalAndInstallments() {
        var schedule = calculator.calculate(
                LocalDate.of(2026, 11, 24), 24, PremiumFrequency.MONTHLY, new BigDecimal("1250.00"));

        assertThat(schedule.maturityDate()).isEqualTo(LocalDate.of(2028, 11, 23));
        assertThat(schedule.totalPremium()).isEqualByComparingTo("30000.00");
        assertThat(schedule.installments()).hasSize(24);
        assertThat(schedule.installments().getFirst().dueDate()).isEqualTo(LocalDate.of(2026, 11, 24));
        assertThat(schedule.installments().getLast().dueDate()).isEqualTo(LocalDate.of(2028, 10, 24));
    }

    @Test
    void calculatesQuarterlyInstallmentsFromTermMonths() {
        var schedule = calculator.calculate(
                LocalDate.of(2026, 11, 24), 12, PremiumFrequency.QUARTERLY, new BigDecimal("7500.00"));

        assertThat(schedule.totalPremium()).isEqualByComparingTo("30000.00");
        assertThat(schedule.installments()).hasSize(4);
        assertThat(schedule.installments().get(3).dueDate()).isEqualTo(LocalDate.of(2027, 8, 24));
    }
}