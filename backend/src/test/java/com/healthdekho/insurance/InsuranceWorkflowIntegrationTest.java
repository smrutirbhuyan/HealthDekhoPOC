package com.healthdekho.insurance;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.repository.CustomerRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.entity.PolicyStatus;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import com.healthdekho.insurance.product.repository.InsuranceProductRepository;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.installment.entity.PaymentStatus;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;

@SpringBootTest(properties = {
        "app.customer.password=customer-secret",
        "app.operator.email=operator@example.com",
        "app.operator.password=operator-secret"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class InsuranceWorkflowIntegrationTest {

    private static final String CUSTOMER_EMAIL = "test.customer@example.com";
    private static final String CUSTOMER_PASSWORD = "customer-secret";
    private static final String PRODUCT_CODE = "HD-TEST-TERM";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomerRepository customers;
    @Autowired private InsuranceProductRepository products;
    @Autowired private CustomerPolicyRepository policies;
    @Autowired private PremiumInstallmentRepository installments;
    @Autowired private PremiumPaymentRepository payments;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Customer customer;
    private InsuranceProduct product;

    @BeforeEach
    void setUp() {
        customer = new Customer();
        customer.setEmail(CUSTOMER_EMAIL);
        customer.setFullName("Test Customer");
        customer.setDateOfBirth(LocalDate.of(1990, 4, 15));
        customer.setPhone("9876501001");
        customer = customers.saveAndFlush(customer);
        product = product(PRODUCT_CODE);
    }

    @Test
    void sharedEnvironmentPasswordAuthenticatesExistingDatabaseCustomer() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", CUSTOMER_EMAIL, "password", CUSTOMER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CUSTOMER_EMAIL))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));

        mockMvc.perform(get("/api/auth/me").with(httpBasic(CUSTOMER_EMAIL, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registrationUsesDatabaseProductAndWritesItsInstallmentSchedule() throws Exception {
        LocalDate startDate = LocalDate.now().plusDays(1);
        String request = objectMapper.writeValueAsString(Map.of(
                "productCode", PRODUCT_CODE, "startDate", startDate));

        MvcResult result = mockMvc.perform(post("/api/policies")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policy.maturityDate").value(startDate.plusYears(1).toString()))
                .andExpect(jsonPath("$.policy.totalPremiumPayable").value(1200.0))
                .andReturn();

        JsonNode registered = objectMapper.readTree(result.getResponse().getContentAsString());
        String policyNumber = registered.path("policyNumber").asText();
        mockMvc.perform(get("/api/policies/{policyNumber}/installments", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[0].paymentStatus").value("PENDING"));

        mockMvc.perform(post("/api/policies")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());
    }

    @Test
    void overduePaymentRecordsTenPercentPenaltyAndKeepsPolicyStatusValid() throws Exception {
        String policyNumber = registerPolicy(LocalDate.now().plusDays(1));
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber).orElseThrow();
        PremiumInstallment first = installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).getFirst();
        first.setDueDate(LocalDate.now().minusMonths(2));
        first.setGracePeriodEndDate(LocalDate.now().minusMonths(1));
        installments.saveAndFlush(first);

        mockMvc.perform(post("/api/policies/{policyNumber}/payments", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", new BigDecimal("110.00"),
                                "installmentIds", java.util.List.of(first.getId()),
                                "paymentMethod", "UPI"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.penaltyAmount").value(10.0))
                .andExpect(jsonPath("$.transactions[0].amountPaid").value(100.0))
                .andExpect(jsonPath("$.transactions[0].penaltyAmount").value(10.0));

        PremiumInstallment saved = installments.findById(first.getId()).orElseThrow();
        assertEquals(new BigDecimal("110.00"), saved.getPaidAmount());
        assertEquals(new BigDecimal("10.00"), saved.getPenaltyAmount());
        assertEquals(PaymentStatus.PAID, saved.getPaymentStatus());
        assertEquals(PolicyStatus.ACTIVE, policy.getStatus());
        assertEquals(1, payments.count());
    }

    @Test
    void claimApprovalRequiresValidPolicyPremiumsAndVerifiedDocuments() throws Exception {
        CustomerPolicy policy = policyForClaim("HD-CLAIM-VALID", true);
        MvcResult submitted = mockMvc.perform(post("/api/claims")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "policyNumber", policy.getPolicyNumber(),
                                "claimDate", LocalDate.now(),
                                "claimAmount", new BigDecimal("25000.00"),
                                "claimDescription", "Hospitalization expenses",
                                "documentsAttached", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.premiumComplianceStatus").value("COMPLIANT"))
                .andExpect(jsonPath("$.claimStatus").value("PENDING_REVIEW"))
                .andReturn();
        String claimNumber = objectMapper.readTree(submitted.getResponse().getContentAsString())
                .path("claimNumber").asText();

        mockMvc.perform(put("/api/claims/{claimNumber}/review", claimNumber)
                        .with(httpBasic("operator@example.com", "operator-secret"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentStatus":"VERIFIED","decision":"APPROVE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimStatus").value("APPROVED"))
                .andExpect(jsonPath("$.approverId").value("operator@example.com"));
    }

    @Test
    void claimWithUnpaidPremiumCannotBeApproved() throws Exception {
        CustomerPolicy policy = policyForClaim("HD-CLAIM-UNPAID", false);
        mockMvc.perform(post("/api/claims")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "policyNumber", policy.getPolicyNumber(),
                                "claimDate", LocalDate.now(),
                                "claimAmount", new BigDecimal("5000.00"),
                                "claimDescription", "Unpaid premium test",
                                "documentsAttached", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.premiumComplianceStatus").value("NON_COMPLIANT"))
                .andExpect(jsonPath("$.claimStatus").value("REJECTED"));
    }

    @Test
    void claimDocumentsMustBeAttachedBeforeTheyCanBeVerified() throws Exception {
        CustomerPolicy policy = policyForClaim("HD-CLAIM-NO-DOC", true);
        MvcResult submitted = mockMvc.perform(post("/api/claims")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "policyNumber", policy.getPolicyNumber(),
                                "claimDate", LocalDate.now(),
                                "claimAmount", new BigDecimal("5000.00"),
                                "claimDescription", "Documents not attached",
                                "documentsAttached", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimStatus").value("PENDING_DOCUMENTS"))
                .andReturn();
        String claimNumber = objectMapper.readTree(submitted.getResponse().getContentAsString())
                .path("claimNumber").asText();

        mockMvc.perform(put("/api/claims/{claimNumber}/review", claimNumber)
                        .with(httpBasic("operator@example.com", "operator-secret"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"documentStatus":"VERIFIED","decision":"APPROVE"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void supportedPolicySearchReturnsPersistedPolicy() throws Exception {
        String policyNumber = registerPolicy(LocalDate.now().plusDays(1));
        mockMvc.perform(get("/api/policies/search")
                        .param("policyNumber", policyNumber)
                        .param("dateOfBirth", "1990-04-15")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].policyNumber").value(policyNumber));
    }

    private InsuranceProduct product(String code) {
        InsuranceProduct result = new InsuranceProduct();
        result.setProductCode(code);
        result.setPolicyName("HealthDekho Test Cover");
        result.setPolicyType(PolicyType.HEALTH);
        result.setTermYears(1);
        result.setPremiumFrequency(PremiumFrequency.MONTHLY);
        result.setPremiumAmount(new BigDecimal("100.00"));
        result.setSumInsured(new BigDecimal("50000.00"));
        result.setMinEntryAge(18);
        result.setMaxEntryAge(60);
        result.setActive(true);
        return products.saveAndFlush(result);
    }

    private CustomerPolicy policyForClaim(String code, boolean paid) {
        InsuranceProduct claimProduct = product(code);
        LocalDate startDate = LocalDate.now().minusMonths(2);
        CustomerPolicy policy = new CustomerPolicy();
        policy.setPolicyNumber("HDK-TEST-" + UUID.randomUUID().toString().substring(0, 8));
        policy.setCustomer(customer);
        policy.setProduct(claimProduct);
        policy.setStartDate(startDate);
        policy.setMaturityDate(startDate.plusYears(1));
        policy.setPolicyTermYears(1);
        policy.setPremiumFrequency(PremiumFrequency.MONTHLY);
        policy.setPremiumAmount(new BigDecimal("100.00"));
        policy.setSumInsured(new BigDecimal("50000.00"));
        policy.setTotalPremiumPayable(new BigDecimal("1200.00"));
        policy.setStatus(PolicyStatus.ACTIVE);
        CustomerPolicy savedPolicy = policies.saveAndFlush(policy);

        PremiumInstallment installment = new PremiumInstallment();
        installment.setPolicy(savedPolicy);
        installment.setInstallmentNumber(1);
        installment.setDueDate(startDate);
        installment.setGracePeriodEndDate(startDate.plusMonths(1));
        installment.setScheduledAmount(new BigDecimal("100.00"));
        installment.setPenaltyAmount(BigDecimal.ZERO.setScale(2));
        installment.setPaidAmount(paid ? new BigDecimal("100.00") : BigDecimal.ZERO.setScale(2));
        installment.setPaymentStatus(paid ? PaymentStatus.PAID : PaymentStatus.PENDING);
        PremiumInstallment savedInstallment = installments.saveAndFlush(installment);

        if (paid) {
            PremiumPayment payment = new PremiumPayment();
            payment.setInstallment(savedInstallment);
            payment.setPaymentDate(LocalDate.now().minusMonths(1));
            payment.setAmountPaid(new BigDecimal("100.00"));
            payment.setPenaltyAmount(BigDecimal.ZERO.setScale(2));
            payment.setPaymentMethod("UPI");
            payments.saveAndFlush(payment);
        }
        return savedPolicy;
    }

    private String registerPolicy(LocalDate startDate) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/policies")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productCode", PRODUCT_CODE, "startDate", startDate))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("policyNumber").asText();
    }
}
