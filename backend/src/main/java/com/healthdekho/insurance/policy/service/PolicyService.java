package com.healthdekho.insurance.policy.service;

import com.healthdekho.insurance.common.ApiException;
import com.healthdekho.insurance.policy.dto.InstallmentView;
import com.healthdekho.insurance.policy.dto.PageView;
import com.healthdekho.insurance.policy.dto.PaymentView;
import com.healthdekho.insurance.policy.dto.PolicyView;
import com.healthdekho.insurance.policy.dto.RegisterRequest;
import com.healthdekho.insurance.policy.dto.RegistrationPreview;
import com.healthdekho.insurance.policy.dto.RegistrationResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.service.ProductService;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.installment.entity.PaymentStatus;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;

@Service
@Transactional(readOnly = true)
public class PolicyService {

    private final CustomerService customers;
    private final ProductService products;
    private final CustomerPolicyRepository policies;
    private final PremiumInstallmentRepository installments;
    private final PremiumPaymentRepository payments;
    private final PolicyScheduleCalculator calculator;

    public PolicyService(CustomerService customers, ProductService products, CustomerPolicyRepository policies,
                         PremiumInstallmentRepository installments, PremiumPaymentRepository payments,
                         PolicyScheduleCalculator calculator) {
        this.customers = customers;
        this.products = products;
        this.policies = policies;
        this.installments = installments;
        this.payments = payments;
        this.calculator = calculator;
    }

    public List<PolicyView> mine(String email) {
        Customer customer = customers.requireByEmail(email);
        return policies.findByCustomer_IdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(this::view)
                .toList();
    }

    public RegistrationPreview preview(String email, String productCode, LocalDate startDate) {
        Customer customer = customers.requireByEmail(email);
        InsuranceProduct product = products.requireActive(productCode);
        LocalDate effectiveStartDate = startDate == null ? LocalDate.now() : startDate;
        int age = Period.between(customer.getDateOfBirth(), effectiveStartDate).getYears();
        boolean eligible = customer.getDateOfBirth() != null
                && !customer.getDateOfBirth().isAfter(LocalDate.now())
                && age >= product.getMinEntryAge() && age <= product.getMaxEntryAge();
        var schedule = calculator.calculate(effectiveStartDate, product.getTermMonths(),
                product.getPremiumFrequency(), product.getPremiumAmount());
        return new RegistrationPreview(customer.getFullName(), customer.getDateOfBirth(), customer.getPhone(),
                product.getProductCode(), product.getPolicyName(), product.getPolicyType(), product.getTermMonths(),
                effectiveStartDate, schedule.maturityDate(), product.getPremiumFrequency(), product.getPremiumAmount(),
                product.getSumInsured(), schedule.totalPremium(), eligible,
                eligible ? "Eligible for this product" : "Age is outside the product's entry range");
    }

    @Transactional
    public RegistrationResult register(String email, RegisterRequest request) {
        Customer customer = customers.requireByEmail(email);
        InsuranceProduct product = products.requireActive(request.productCode());
        if (request.startDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("Policy start date cannot be in the past");
        }
        int age = Period.between(customer.getDateOfBirth(), request.startDate()).getYears();
        if (age < product.getMinEntryAge() || age > product.getMaxEntryAge()) {
            throw ApiException.badRequest("Customer does not meet the product entry-age requirements");
        }
        if (policies.existsByCustomer_IdAndProduct_Id(customer.getId(), product.getId())) {
            throw ApiException.conflict("This customer already has a policy for the selected product");
        }

        PolicyScheduleCalculator.Schedule schedule = calculator.calculate(request.startDate(), product.getTermMonths(),
                product.getPremiumFrequency(), product.getPremiumAmount());
        CustomerPolicy policy = new CustomerPolicy();
        policy.setPolicyNumber("HDK-" + LocalDate.now().getYear() + "-"
                + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));
        policy.setCustomer(customer);
        policy.setProduct(product);
        policy.setStartDate(request.startDate());
        policy.setMaturityDate(schedule.maturityDate());
        policy.setPolicyTermYears(product.getTermYears());
        policy.setPremiumFrequency(product.getPremiumFrequency());
        policy.setPremiumAmount(product.getPremiumAmount());
        policy.setSumInsured(product.getSumInsured());
        policy.setTotalPremiumPayable(schedule.totalPremium());
        policy = policies.saveAndFlush(policy);

        CustomerPolicy savedPolicy = policy;
        List<PremiumInstallment> scheduleRows = schedule.installments().stream().map(plan -> {
            PremiumInstallment installment = new PremiumInstallment();
            installment.setPolicy(savedPolicy);
            installment.setInstallmentNumber(plan.number());
            installment.setDueDate(plan.dueDate());
            installment.setGracePeriodEndDate(plan.gracePeriodEndDate());
            installment.setScheduledAmount(plan.amount());
            installment.setPaidAmount(BigDecimal.ZERO.setScale(2));
            installment.setPaymentStatus(PaymentStatus.PENDING);
            return installment;
        }).toList();
        installments.saveAll(scheduleRows);
        return new RegistrationResult(policy.getPolicyNumber(), "Policy registered successfully", view(policy));
    }

    public PolicyView findVisible(String policyNumber, Authentication authentication) {
        CustomerPolicy policy = requireVisiblePolicy(policyNumber, authentication);
        return view(policy);
    }

    public List<InstallmentView> installmentViews(String policyNumber, Authentication authentication) {
        CustomerPolicy policy = requireVisiblePolicy(policyNumber, authentication);
        List<PremiumInstallment> rows = installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId());
        Set<Long> installmentIds = rows.stream().map(PremiumInstallment::getId).collect(Collectors.toSet());
        Map<Long, List<PremiumPayment>> paymentHistory = payments.findByInstallment_IdInOrderByPaymentDateDesc(installmentIds)
                .stream().collect(Collectors.groupingBy(payment -> payment.getInstallment().getId()));
        LocalDate today = LocalDate.now();
        return rows.stream().map(row -> installmentView(row, paymentHistory.getOrDefault(row.getId(), List.of()), today))
                .toList();
    }

    public PageView<PolicyView> search(String email, boolean operator, String policyNumber, String customerName,
                                       LocalDate dateOfBirth, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw ApiException.badRequest("Page must be non-negative and size must be between 1 and 50");
        }
        boolean hasPolicyNumber = policyNumber != null && !policyNumber.isBlank();
        boolean hasName = customerName != null && !customerName.isBlank();
        if ((!hasPolicyNumber && !hasName) || (dateOfBirth != null && !hasPolicyNumber)
                || (hasName && hasPolicyNumber)) {
            throw ApiException.badRequest("Search by policy number, customer name, or policy number and date of birth");
        }

        Page<CustomerPolicy> result;
        PageRequest pageRequest = PageRequest.of(page, size);
        Long customerId = operator ? null : customers.requireByEmail(email).getId();
        if (hasName) {
            result = operator
                    ? policies.findByCustomer_FullNameContainingIgnoreCase(customerName.trim(), pageRequest)
                    : policies.findByCustomer_IdAndCustomer_FullNameContainingIgnoreCase(
                            customerId, customerName.trim(), pageRequest);
        } else if (dateOfBirth != null) {
            result = operator
                    ? policies.findByPolicyNumberIgnoreCaseAndCustomer_DateOfBirth(
                            policyNumber.trim(), dateOfBirth, pageRequest)
                    : policies.findByCustomer_IdAndPolicyNumberIgnoreCaseAndCustomer_DateOfBirth(
                            customerId, policyNumber.trim(), dateOfBirth, pageRequest);
        } else {
            result = operator
                    ? policies.findByPolicyNumberIgnoreCase(policyNumber.trim(), pageRequest)
                    : policies.findByCustomer_IdAndPolicyNumberIgnoreCase(
                            customerId, policyNumber.trim(), pageRequest);
        }

        if (!operator) {
            Long visibleCustomerId = customers.requireByEmail(email).getId();
            if (result.getContent().stream().anyMatch(policy -> !policy.getCustomer().getId().equals(visibleCustomerId))) {
                throw ApiException.notFound("No policy matched the supplied search criteria");
            }
        }
        return new PageView<>(result.getContent().stream().map(this::view).toList(), page, size,
                result.getTotalElements(), result.getTotalPages());
    }

    private CustomerPolicy requireVisiblePolicy(String policyNumber, Authentication authentication) {
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> ApiException.notFound("Policy was not found"));
        boolean operator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OPERATOR"));
        if (!operator) {
            Customer customer = customers.requireByEmail(authentication.getName());
            if (!policy.getCustomer().getId().equals(customer.getId())) {
                throw ApiException.notFound("Policy was not found");
            }
        }
        return policy;
    }

    private PolicyView view(CustomerPolicy policy) {
        List<PremiumInstallment> rows = installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId());
        Set<Long> installmentIds = rows.stream().map(PremiumInstallment::getId).collect(Collectors.toSet());
        List<PremiumPayment> history = installmentIds.isEmpty()
                ? List.of() : payments.findByInstallment_IdInOrderByPaymentDateDesc(installmentIds);
        BigDecimal totalPaid = history.stream().map(PremiumPayment::getAmountPaid)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = rows.stream()
                .map(row -> row.getScheduledAmount().subtract(history.stream()
                        .filter(payment -> payment.getInstallment().getId().equals(row.getId()))
                        .map(PremiumPayment::getAmountPaid).reduce(BigDecimal.ZERO, BigDecimal::add))
                        .max(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        return new PolicyView(policy.getPolicyNumber(), policy.getCustomer().getFullName(),
                policy.getCustomer().getDateOfBirth(), policy.getProduct().getProductCode(),
                policy.getProduct().getPolicyName(), policy.getProduct().getPolicyType(),
                Math.multiplyExact(policy.getPolicyTermYears(), 12), policy.getStartDate(), policy.getMaturityDate(),
                policy.getPremiumFrequency(), policy.getPremiumAmount(), policy.getSumInsured(),
                policy.getTotalPremiumPayable(), policy.getStatus(), totalPaid, remaining);
    }

    private InstallmentView installmentView(PremiumInstallment row, List<PremiumPayment> history, LocalDate today) {
        BigDecimal totalDue = row.getScheduledAmount().add(
                row.getPenaltyAmount() == null ? BigDecimal.ZERO : row.getPenaltyAmount());
        BigDecimal amountPaid = row.getPaidAmount() == null ? BigDecimal.ZERO : row.getPaidAmount();
        BigDecimal premiumRemaining = totalDue.subtract(amountPaid).max(BigDecimal.ZERO);
        PaymentStatus status = row.getPaymentStatus();
        if (status != PaymentStatus.PAID && today.isAfter(row.getGracePeriodEndDate())) {
            status = PaymentStatus.OVERDUE;
        }
        List<PaymentView> paymentViews = history.stream().map(payment -> new PaymentView(
                payment.getTransactionReference() == null ? payment.getReceiptNumber() : payment.getTransactionReference(),
                payment.getPaymentDate(), payment.getAmountPaid(),
                payment.getPenaltyAmount(), payment.getPaymentMethod(), payment.getCreatedAt())).toList();
        return new InstallmentView(row.getId(), row.getInstallmentNumber(), row.getScheduledAmount(), amountPaid,
                premiumRemaining, row.getDueDate(), row.getGracePeriodEndDate(), status, paymentViews);
    }
}