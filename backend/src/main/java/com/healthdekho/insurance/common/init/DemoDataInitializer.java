package com.healthdekho.insurance.common.init;

import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.entity.CustomerStatus;
import com.healthdekho.insurance.customer.repository.CustomerRepository;
import com.healthdekho.insurance.installment.entity.PaymentStatus;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.policy.service.PolicyScheduleCalculator;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.repository.InsuranceProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.seed.demo-data", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {

    private final CustomerRepository customers;
    private final InsuranceProductRepository products;
    private final CustomerPolicyRepository policies;
    private final PremiumInstallmentRepository installments;
    private final PremiumPaymentRepository payments;
    private final PasswordEncoder passwordEncoder;
    private final PolicyScheduleCalculator calculator;
    private final String demoPassword;
    private final boolean seedSamplePolicies;

    public DemoDataInitializer(CustomerRepository customers, InsuranceProductRepository products,
                               CustomerPolicyRepository policies, PremiumInstallmentRepository installments,
                               PremiumPaymentRepository payments, PasswordEncoder passwordEncoder,
                               PolicyScheduleCalculator calculator,
                               @Value("${app.seed.password:}") String demoPassword,
                               @Value("${app.seed.sample-policies:false}") boolean seedSamplePolicies) {
        this.customers = customers;
        this.products = products;
        this.policies = policies;
        this.installments = installments;
        this.payments = payments;
        this.passwordEncoder = passwordEncoder;
        this.calculator = calculator;
        this.demoPassword = demoPassword;
        this.seedSamplePolicies = seedSamplePolicies;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (demoPassword.isBlank()) {
            return;
        }
        Customer aarav = customer("aarav.sharma@example.com", "Aarav Sharma", "1990-04-15", "9876501001");
        Customer meera = customer("meera.iyer@example.com", "Meera Iyer", "1985-09-22", "9876501002");
        customer("rohan.verma@example.com", "Rohan Verma", "2000-01-10", "9876501003");
        if (seedSamplePolicies) {
            seedPolicy(aarav, "HD-TERM-001", "HDP-2026-0001", 500);
            seedPolicy(meera, "HD-HEALTH-001", "HDP-2026-0002", 0);
        }
    }

    private Customer customer(String email, String name, String birthDate, String phone) {
        return customers.findByEmailIgnoreCase(email).orElseGet(() -> {
            Customer customer = new Customer();
            customer.setEmail(email);
            customer.setPasswordHash(passwordEncoder.encode(demoPassword));
            customer.setFullName(name);
            customer.setDateOfBirth(LocalDate.parse(birthDate));
            customer.setPhone(phone);
            customer.setStatus(CustomerStatus.ACTIVE);
            return customers.save(customer);
        });
    }

    private void seedPolicy(Customer customer, String productCode, String policyNumber, int partialAmount) {
        InsuranceProduct product = products.findByProductCodeAndActiveTrueAndPolicyTypeIn(
                productCode, List.of(PolicyType.values()))
                .orElseThrow(() -> new IllegalStateException("Supported sample product was not found: " + productCode));
        if (policies.existsByCustomer_IdAndProduct_Id(customer.getId(), product.getId())
                || policies.existsByPolicyNumberIgnoreCase(policyNumber)) {
            return;
        }
        LocalDate startDate = LocalDate.of(2026, 11, 20);
        PolicyScheduleCalculator.Schedule schedule = calculator.calculate(startDate, product.getTermMonths(),
                product.getPremiumFrequency(), product.getPremiumAmount());
        CustomerPolicy policy = new CustomerPolicy();
        policy.setPolicyNumber(policyNumber);
        policy.setCustomer(customer);
        policy.setProduct(product);
        policy.setStartDate(startDate);
        policy.setMaturityDate(schedule.maturityDate());
        policy.setPremiumFrequency(product.getPremiumFrequency());
        policy.setPremiumAmount(product.getPremiumAmount());
        policy.setSumInsured(product.getSumInsured());
        policy.setTotalPremiumPayable(schedule.totalPremium());
        policy = policies.saveAndFlush(policy);

        CustomerPolicy savedPolicy = policy;
        List<PremiumInstallment> rows = schedule.installments().stream().map(plan -> {
            PremiumInstallment row = new PremiumInstallment();
            row.setPolicy(savedPolicy);
            row.setInstallmentNumber(plan.number());
            row.setDueDate(plan.dueDate());
            row.setGracePeriodEndDate(plan.gracePeriodEndDate());
            row.setScheduledAmount(plan.amount());
            row.setPaidAmount(BigDecimal.ZERO.setScale(2));
            row.setPaymentStatus(PaymentStatus.PENDING);
            return row;
        }).toList();
        if (!rows.isEmpty()) {
            PremiumInstallment first = rows.getFirst();
            BigDecimal paid = partialAmount == 0 ? first.getScheduledAmount() : BigDecimal.valueOf(partialAmount).setScale(2);
            first.setPaidAmount(paid);
            first.setPaymentStatus(paid.compareTo(first.getScheduledAmount()) == 0
                    ? PaymentStatus.PAID : PaymentStatus.PARTIALLY_PAID);
            installments.saveAll(rows);

            PremiumPayment payment = new PremiumPayment();
            payment.setInstallment(first);
            payment.setTransactionReference("TXN-DEMO-" + policyNumber);
            payment.setPaymentDate(startDate);
            payment.setAmountPaid(paid);
            payment.setPenaltyAmount(BigDecimal.ZERO.setScale(2));
            payment.setPaymentMethod("UPI");
            payments.save(payment);
        }
    }
}
