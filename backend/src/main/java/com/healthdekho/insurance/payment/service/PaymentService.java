package com.healthdekho.insurance.payment.service;

import com.healthdekho.insurance.common.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.payment.dto.PaymentRequest;
import com.healthdekho.insurance.payment.dto.PaymentResult;
import com.healthdekho.insurance.payment.dto.TransactionView;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.installment.entity.PaymentStatus;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;

@Service
public class PaymentService {

    private static final Set<String> PAYMENT_METHODS = Set.of("UPI", "NET_BANKING", "CARD", "CASH", "OTHER");

    private final CustomerService customers;
    private final CustomerPolicyRepository policies;
    private final PremiumInstallmentRepository installments;
    private final PremiumPaymentRepository payments;
    private final Clock clock;

    public PaymentService(CustomerService customers, CustomerPolicyRepository policies,
                          PremiumInstallmentRepository installments, PremiumPaymentRepository payments,
                          Clock clock) {
        this.customers = customers;
        this.policies = policies;
        this.installments = installments;
        this.payments = payments;
        this.clock = clock;
    }

    @Transactional
    public PaymentResult pay(String policyNumber, PaymentRequest request,
                                         Authentication authentication) {
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber)
                .orElseThrow(() -> ApiException.notFound("Policy was not found"));
        assertCanManage(policy, authentication);

        Set<Long> selectedIds = new HashSet<>(request.installmentIds());
        if (selectedIds.size() != request.installmentIds().size()) {
            throw ApiException.badRequest("Installments must be selected only once");
        }
        String method = request.paymentMethod().trim().toUpperCase(java.util.Locale.ROOT);
        if (!PAYMENT_METHODS.contains(method)) {
            throw ApiException.badRequest("Payment method is not supported");
        }

        List<PremiumInstallment> selected = installments.lockSelectedForPayment(policy.getId(), selectedIds);
        if (selected.size() != selectedIds.size()) {
            throw ApiException.badRequest("One or more selected installments do not belong to this policy");
        }
        List<PremiumPayment> existingPayments = selected.isEmpty()
                ? List.of()
                : payments.findByInstallment_IdInOrderByPaymentDateDesc(
                        selected.stream().map(PremiumInstallment::getId).toList());
        var paymentsByInstallment = existingPayments.stream()
                .collect(java.util.stream.Collectors.groupingBy(payment -> payment.getInstallment().getId()));
        if (selected.stream().anyMatch(installment -> isSettled(installment,
                paymentsByInstallment.getOrDefault(installment.getId(), List.of())))) {
            throw ApiException.conflict("A selected installment is already fully paid");
        }

        LocalDate paymentDate = LocalDate.now(clock);
        BigDecimal unallocated = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        List<TransactionView> transactions = new ArrayList<>();
        BigDecimal totalPenaltyPaid = BigDecimal.ZERO.setScale(2);

        for (PremiumInstallment installment : selected) {
            if (unallocated.signum() == 0) {
                break;
            }
            List<PremiumPayment> history = paymentsByInstallment.getOrDefault(installment.getId(), List.of());
            BigDecimal premiumPaid = history.stream().map(PremiumPayment::getAmountPaid)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal penaltyPaid = history.stream().map(PremiumPayment::getPenaltyAmount)
                    .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal premiumRemaining = installment.getScheduledAmount().subtract(premiumPaid).max(BigDecimal.ZERO);
            BigDecimal penaltyDue = installment.getPenaltyAmount() == null
                    ? BigDecimal.ZERO : installment.getPenaltyAmount();
            if (paymentDate.isAfter(installment.getGracePeriodEndDate()) && penaltyDue.signum() == 0) {
                penaltyDue = premiumRemaining.multiply(new BigDecimal("0.10"))
                        .setScale(2, RoundingMode.HALF_UP);
                installment.setPenaltyAmount(penaltyDue);
            }
            BigDecimal penaltyRemaining = penaltyDue.subtract(penaltyPaid).max(BigDecimal.ZERO);
            BigDecimal premiumApplied = unallocated.min(premiumRemaining);
            BigDecimal penaltyApplied = unallocated.subtract(premiumApplied).min(penaltyRemaining);
            if (premiumApplied.signum() == 0) {
                throw ApiException.badRequest("A payment must include a premium amount");
            }
            if (premiumApplied.compareTo(premiumRemaining) == 0
                    && penaltyApplied.compareTo(penaltyRemaining) < 0
                    && unallocated.compareTo(premiumRemaining.add(penaltyRemaining)) < 0) {
                throw ApiException.badRequest("The remaining premium and late-payment penalty must be paid together");
            }
            BigDecimal applied = premiumApplied.add(penaltyApplied);
            installment.setPaidAmount(paidAmount(installment).add(applied));
            installment.setPaymentStatus(nextStatus(installment));

            PremiumPayment payment = new PremiumPayment();
            payment.setInstallment(installment);
            payment.setTransactionReference("TXN-" + UUID.randomUUID().toString().replace("-", "").toUpperCase());
            payment.setPaymentDate(paymentDate);
            payment.setAmountPaid(premiumApplied);
            payment.setPenaltyAmount(penaltyApplied);
            payment.setPaymentMethod(method);
            payments.save(payment);

            transactions.add(new TransactionView(payment.getTransactionReference(), installment.getId(),
                    installment.getInstallmentNumber(), paymentDate, premiumApplied, penaltyApplied, method));
            totalPenaltyPaid = totalPenaltyPaid.add(penaltyApplied);
            unallocated = unallocated.subtract(applied);
        }

        if (unallocated.signum() > 0) {
            throw ApiException.badRequest("Payment exceeds the remaining amount on the selected installments");
        }

        return new PaymentResult(policy.getPolicyNumber(), request.amount().setScale(2),
                totalPenaltyPaid, policy.getStatus().name(), List.copyOf(transactions));
    }

    private void assertCanManage(CustomerPolicy policy, Authentication authentication) {
        boolean operator = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OPERATOR"));
        if (!operator) {
            Customer customer = customers.requireByEmail(authentication.getName());
            if (!policy.getCustomer().getId().equals(customer.getId())) {
                throw ApiException.notFound("Policy was not found");
            }
        }
    }

    private PaymentStatus nextStatus(PremiumInstallment installment) {
        BigDecimal totalDue = installment.getScheduledAmount().add(
                installment.getPenaltyAmount() == null ? BigDecimal.ZERO : installment.getPenaltyAmount());
        if (installment.getPaidAmount().compareTo(totalDue) >= 0) {
            return PaymentStatus.PAID;
        }
        if (paidAmount(installment).signum() > 0) {
            return PaymentStatus.PARTIALLY_PAID;
        }
        return LocalDate.now(clock).isAfter(installment.getGracePeriodEndDate())
                ? PaymentStatus.OVERDUE : PaymentStatus.PENDING;
    }

    private boolean isSettled(PremiumInstallment installment, List<PremiumPayment> history) {
        BigDecimal penaltyPaid = history.stream().map(PremiumPayment::getPenaltyAmount)
                .filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalDue = installment.getScheduledAmount().add(
                installment.getPenaltyAmount() == null ? BigDecimal.ZERO : installment.getPenaltyAmount());
        return paidAmount(installment).compareTo(totalDue) >= 0 && penaltyPaid
                .compareTo(installment.getPenaltyAmount() == null ? BigDecimal.ZERO : installment.getPenaltyAmount()) >= 0;
    }

    private BigDecimal paidAmount(PremiumInstallment installment) {
        return installment.getPaidAmount() == null ? BigDecimal.ZERO : installment.getPaidAmount();
    }
}
