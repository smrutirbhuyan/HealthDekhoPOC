package com.healthdekho.insurance;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.entity.CustomerStatus;
import com.healthdekho.insurance.customer.repository.CustomerRepository;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;
import com.healthdekho.insurance.payment.entity.PremiumPayment;
import com.healthdekho.insurance.payment.repository.PremiumPaymentRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import com.healthdekho.insurance.product.repository.InsuranceProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.operator.email=operator@example.com",
        "app.operator.password=operator-secret"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PaymentRollbackIntegrationTest {

    private static final String EMAIL = "payment.rollback@example.com";
    private static final String PASSWORD = "rollback-secret";
    private static final String PRODUCT_CODE = "HD-ROLLBACK-TERM";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CustomerRepository customers;
    @Autowired private InsuranceProductRepository products;
    @Autowired private CustomerPolicyRepository policies;
    @Autowired private PremiumInstallmentRepository installments;
    @Autowired private PremiumPaymentRepository payments;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE SEQUENCE IF NOT EXISTS policy_number_seq START WITH 1");
        Customer customer = new Customer();
        customer.setEmail(EMAIL);
        customer.setPasswordHash(passwordEncoder.encode(PASSWORD));
        customer.setFullName("Payment Rollback");
        customer.setDateOfBirth(LocalDate.of(1990, 4, 15));
        customer.setPhone("9876501010");
        customer.setStatus(CustomerStatus.ACTIVE);
        customers.saveAndFlush(customer);

        InsuranceProduct product = new InsuranceProduct();
        product.setProductCode(PRODUCT_CODE);
        product.setPolicyName("Rollback Test Cover");
        product.setPolicyType(PolicyType.TERM);
        product.setTermMonths(12);
        product.setPremiumFrequency(PremiumFrequency.MONTHLY);
        product.setPremiumAmount(new BigDecimal("100.00"));
        product.setSumInsured(new BigDecimal("50000.00"));
        product.setMinEntryAge(18);
        product.setMaxEntryAge(60);
        product.setActive(true);
        products.saveAndFlush(product);
    }

    @Test
    void overpaymentRollsBackInstallmentUpdatesAndPaymentHistory() throws Exception {
        MvcResult registration = mockMvc.perform(post("/api/policies")
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productCode", PRODUCT_CODE, "startDate", LocalDate.now().plusDays(1)))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode registered = objectMapper.readTree(registration.getResponse().getContentAsString());
        String policyNumber = registered.path("policyNumber").asText();
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber).orElseThrow();
        List<PremiumInstallment> rows = installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId());

        mockMvc.perform(get("/api/policies/{policyNumber}/installments", policyNumber)
                        .with(httpBasic(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(12)));

        List<Long> selectedIds = rows.stream().limit(2).map(PremiumInstallment::getId).toList();
        String paymentBody = objectMapper.writeValueAsString(Map.of(
                "amount", new BigDecimal("250.00"),
                "installmentIds", selectedIds,
                "paymentMethod", "UPI"));
        mockMvc.perform(post("/api/policies/{policyNumber}/payments", policyNumber)
                        .with(httpBasic(EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentBody))
                .andExpect(status().isBadRequest());

        List<PremiumInstallment> persistedRows = installments.findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId());
        org.junit.jupiter.api.Assertions.assertEquals(new BigDecimal("0.00"), persistedRows.get(0).getPaidAmount());
        org.junit.jupiter.api.Assertions.assertEquals(new BigDecimal("0.00"), persistedRows.get(1).getPaidAmount());
        org.junit.jupiter.api.Assertions.assertEquals(0, payments.count());
    }
}