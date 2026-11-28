package com.healthdekho.insurance.claim.service;

import com.healthdekho.insurance.common.ApiException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.claim.dto.ClaimView;
import com.healthdekho.insurance.claim.dto.ReviewClaimRequest;
import com.healthdekho.insurance.claim.dto.SubmitClaimRequest;
import com.healthdekho.insurance.claim.entity.ClaimStatus;
import com.healthdekho.insurance.claim.entity.DocumentStatus;
import com.healthdekho.insurance.claim.entity.InsuranceClaim;
import com.healthdekho.insurance.claim.entity.PremiumComplianceStatus;
import com.healthdekho.insurance.claim.repository.ClaimRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.entity.PolicyStatus;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;

@Service
@Transactional(readOnly = true)
public class ClaimService {

    private final CustomerService customers;
    private final CustomerPolicyRepository policies;
    private final PremiumInstallmentRepository installments;
    private final PremiumPaymentRepository payments;
    private final ClaimRepository claims;
    private final Clock clock;

    public ClaimService(CustomerService customers, CustomerPolicyRepository policies,
                        PremiumInstallmentRepository installments, PremiumPaymentRepository payments,
                        ClaimRepository claims, Clock clock) {
        this.customers = customers;
        this.policies = policies;
        this.installments = installments;
        this.payments = payments;
        this.claims = claims;
        this.clock = clock;
    }

    public List<ClaimView> list(Authentication authentication) {
        boolean operator = isOperator(authentication);
        List<InsuranceClaim> rows = operator
                ? claims.findAllByOrderByCreatedAtDesc()
                : claims.findByCustomer_IdOrderByCreatedAtDesc(
                        customers.requireByEmail(authentication.getName()).getId());
        return rows.stream().map(this::view).toList();
    }

    @Transactional
    public ClaimView submit(String email, SubmitClaimRequest request) {
        Customer customer = customers.requireByEmail(email);
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(request.policyNumber())
                .orElseThrow(() -> ApiException.notFound("Policy was not found"));
        if (!policy.getCustomer().getId().equals(customer.getId())) {
            throw ApiException.notFound("Policy was not found");
        }

        InsuranceClaim claim = new InsuranceClaim();
        claim.setPolicy(policy);
        claim.setCustomer(customer);
        claim.setClaimDate(request.claimDate());
        claim.setClaimAmount(request.claimAmount());
        claim.setClaimDescription(request.claimDescription().trim());
        claim.setDocumentsAttached(request.documentsAttached());
        claim.setDocumentStatus(DocumentStatus.PENDING);

        boolean validPolicy = isPolicyValid(policy, request.claimDate());
        boolean compliantPremiums = arePremiumsCompliant(policy, request.claimDate());
        claim.setPremiumComplianceStatus(compliantPremiums
                ? PremiumComplianceStatus.COMPLIANT : PremiumComplianceStatus.NON_COMPLIANT);
        claim.setAiAssessmentSummary("Deterministic assessment: policy "
                + (validPolicy ? "valid" : "not valid") + " on the claim date; premiums "
                + (compliantPremiums ? "compliant" : "not compliant")
                + ". Document verification requires operator review.");

        if (!validPolicy || !compliantPremiums) {
            claim.setClaimStatus(ClaimStatus.REJECTED);
            claim.setDecisionReason(!validPolicy
                    ? "The policy was not active on the claim date."
                    : "Premium requirements were not met as of the claim date.");
            claim.setDecisionTimestamp(LocalDateTime.now(clock));
            claim.setApproverId("SYSTEM");
        } else if (request.documentsAttached()) {
            claim.setClaimStatus(ClaimStatus.PENDING_REVIEW);
        } else {
            claim.setClaimStatus(ClaimStatus.PENDING_DOCUMENTS);
        }

        return view(claims.save(claim));
    }

    @Transactional
    public ClaimView review(String claimNumber, ReviewClaimRequest request,
                                     Authentication authentication) {
        if (!isOperator(authentication)) {
            throw ApiException.notFound("Claim was not found");
        }
        InsuranceClaim claim = claims.findByClaimNumber(claimNumber)
                .orElseThrow(() -> ApiException.notFound("Claim was not found"));
        if (claim.getClaimStatus() == ClaimStatus.APPROVED || claim.getClaimStatus() == ClaimStatus.REJECTED) {
            throw ApiException.conflict("A final claim decision has already been recorded");
        }

        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        if (request.documentStatus() == DocumentStatus.VERIFIED && !claim.isDocumentsAttached()) {
            throw ApiException.badRequest("Documents must be attached before they can be verified");
        }
        claim.setDocumentStatus(request.documentStatus());
        if (request.documentStatus() == DocumentStatus.REJECTED || decision.equals("REJECT")) {
            claim.setClaimStatus(ClaimStatus.REJECTED);
            claim.setDecisionReason(request.decisionReason() == null || request.decisionReason().isBlank()
                    ? "The claim did not meet the document review requirements."
                    : request.decisionReason().trim());
            recordDecision(claim, authentication.getName());
        } else if (request.documentStatus() != DocumentStatus.VERIFIED) {
            claim.setClaimStatus(ClaimStatus.PENDING_DOCUMENTS);
            claim.setDecisionReason("Required supporting documents have not been verified.");
        } else if (!isPolicyValid(claim.getPolicy(), claim.getClaimDate())
                || !arePremiumsCompliant(claim.getPolicy(), claim.getClaimDate())) {
            claim.setClaimStatus(ClaimStatus.REJECTED);
            claim.setPremiumComplianceStatus(PremiumComplianceStatus.NON_COMPLIANT);
            claim.setDecisionReason("Mandatory policy or premium compliance checks failed.");
            recordDecision(claim, authentication.getName());
        } else if (decision.equals("APPROVE")) {
            claim.setClaimStatus(ClaimStatus.APPROVED);
            claim.setPremiumComplianceStatus(PremiumComplianceStatus.COMPLIANT);
            claim.setDecisionReason(request.decisionReason() == null || request.decisionReason().isBlank()
                    ? "All mandatory policy, premium, and document checks passed."
                    : request.decisionReason().trim());
            recordDecision(claim, authentication.getName());
        } else if (decision.equals("PENDING")) {
            claim.setClaimStatus(ClaimStatus.PENDING_APPROVAL);
            claim.setDecisionReason("Mandatory checks passed; awaiting final approval.");
        } else {
            throw ApiException.badRequest("Decision must be APPROVE, REJECT, or PENDING");
        }
        return view(claims.save(claim));
    }

    private boolean arePremiumsCompliant(CustomerPolicy policy, LocalDate claimDate) {
        List<PremiumInstallment> dueInstallments = installments
                .findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).stream()
                .filter(row -> !row.getDueDate().isAfter(claimDate))
                .toList();
        if (dueInstallments.isEmpty()) {
            return true;
        }
        List<Long> ids = dueInstallments.stream().map(PremiumInstallment::getId).toList();
        Map<Long, BigDecimal> paidByInstallment = payments
                .findByInstallment_IdInOrderByPaymentDateDesc(ids).stream()
                .filter(payment -> !payment.getPaymentDate().isAfter(claimDate))
                .collect(java.util.stream.Collectors.groupingBy(
                        payment -> payment.getInstallment().getId(),
                        java.util.stream.Collectors.reducing(BigDecimal.ZERO, PremiumPayment::getAmountPaid,
                                BigDecimal::add)));
        return dueInstallments.stream().allMatch(row -> paidByInstallment
                .getOrDefault(row.getId(), BigDecimal.ZERO)
                .compareTo(row.getScheduledAmount()) >= 0);
    }

    private boolean isPolicyValid(CustomerPolicy policy, LocalDate claimDate) {
        return policy.getStatus() != PolicyStatus.LAPSED
                && !claimDate.isBefore(policy.getStartDate())
                && claimDate.isBefore(policy.getMaturityDate());
    }

    private void recordDecision(InsuranceClaim claim, String approver) {
        claim.setApproverId(approver);
        claim.setDecisionTimestamp(LocalDateTime.now(clock));
    }

    private boolean isOperator(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_OPERATOR"));
    }

    private ClaimView view(InsuranceClaim claim) {
        return new ClaimView(claim.getClaimNumber(), claim.getPolicy().getPolicyNumber(),
                claim.getCustomer().getFullName(), claim.getClaimDate(), claim.getClaimAmount(),
                claim.getClaimDescription(), claim.isDocumentsAttached(), claim.getDocumentStatus(),
                claim.getPremiumComplianceStatus(), claim.getAiAssessmentSummary(), claim.getClaimStatus(),
                claim.getDecisionReason(), claim.getApproverId(), claim.getDecisionTimestamp(), claim.getCreatedAt());
    }
}
