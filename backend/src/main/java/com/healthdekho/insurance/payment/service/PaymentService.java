package com.healthdekho.insurance.payment.service;

import com.healthdekho.insurance.common.dto.ApiException;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.installment.entity.PaymentStatus;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;
import com.healthdekho.insurance.payment.dto.PaymentRequest;
import com.healthdekho.insurance.payment.dto.PaymentResult;
import com.healthdekho.insurance.payment.dto.TransactionView;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.entity.PolicyStatus;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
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
        if (selected.stream().anyMatch(this::isSettled)) {
            throw ApiException.conflict("A selected installment is already fully paid");
        }

        LocalDate paymentDate = LocalDate.now(clock);
        BigDecimal unallocated = request.amount().setScale(2, RoundingMode.UNNECESSARY);
        List<TransactionView> transactions = new ArrayList<>();

        for (PremiumInstallment installment : selected) {
            if (unallocated.signum() == 0) {
                break;
            }
            BigDecimal remaining = installment.getScheduledAmount().subtract(installment.getPaidAmount());
            BigDecimal applied = unallocated.min(remaining);
            installment.setPaidAmount(installment.getPaidAmount().add(applied));
            installment.setPaymentStatus(nextStatus(installment, paymentDate));

            PremiumPayment payment = new PremiumPayment();
            payment.setInstallment(installment);
            payment.setTransactionReference("TXN-" + UUID.randomUUID().toString().replace("-", "").toUpperCase());
            payment.setPaymentDate(paymentDate);
            payment.setAmountPaid(applied);
            payment.setPenaltyAmount(BigDecimal.ZERO.setScale(2));
            payment.setPaymentMethod(method);
            payments.save(payment);

            transactions.add(new TransactionView(payment.getTransactionReference(), installment.getId(),
                    installment.getInstallmentNumber(), paymentDate, applied, BigDecimal.ZERO.setScale(2), method));
            unallocated = unallocated.subtract(applied);
        }

        if (unallocated.signum() > 0) {
            throw ApiException.badRequest("Payment exceeds the remaining amount on the selected installments");
        }

        if (installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).stream().allMatch(this::isSettled)) {
            policy.setStatus(PolicyStatus.FULLY_PAID);
        }
        return new PaymentResult(policy.getPolicyNumber(), request.amount().setScale(2),
                BigDecimal.ZERO.setScale(2), policy.getStatus().name(), List.copyOf(transactions));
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

    private PaymentStatus nextStatus(PremiumInstallment installment, LocalDate today) {
        if (isSettled(installment)) {
            return PaymentStatus.PAID;
        }
        if (installment.getPaidAmount().signum() > 0) {
            return PaymentStatus.PARTIALLY_PAID;
        }
        return today.isAfter(installment.getGracePeriodEndDate()) ? PaymentStatus.OVERDUE : PaymentStatus.PENDING;
    }

    private boolean isSettled(PremiumInstallment installment) {
        return installment.getPaidAmount().compareTo(installment.getScheduledAmount()) >= 0;
    }
}
