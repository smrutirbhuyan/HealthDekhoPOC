package com.healthdekho.insurance;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import com.healthdekho.insurance.common.dto.ApiException;
import com.healthdekho.insurance.installment.entity.PremiumInstallment;
import com.healthdekho.insurance.installment.repository.PremiumInstallmentRepository;
import com.healthdekho.insurance.policy.entity.CustomerPolicy;
import com.healthdekho.insurance.policy.repository.CustomerPolicyRepository;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.entity.PolicyType;
import com.healthdekho.insurance.product.entity.PremiumFrequency;
import com.healthdekho.insurance.product.repository.InsuranceProductRepository;
import com.healthdekho.insurance.product.service.ProductService;
import com.healthdekho.insurance.recommendation.repository.RecommendationRequestRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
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
    @Autowired private ProductService productService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private CustomerPolicyRepository policies;
    @Autowired private PremiumInstallmentRepository installments;
    @Autowired private RecommendationRequestRepository recommendationRequests;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtEncoder jwtEncoder;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute("CREATE SEQUENCE IF NOT EXISTS policy_number_seq START WITH 1");
        Customer customer = new Customer();
        customer.setEmail(CUSTOMER_EMAIL);
        customer.setPasswordHash(passwordEncoder.encode(CUSTOMER_PASSWORD));
        customer.setFullName("Test Customer");
        customer.setDateOfBirth(LocalDate.of(1990, 4, 15));
        customer.setPhone("9876501001");
        customer.setStatus(CustomerStatus.ACTIVE);
        customers.saveAndFlush(customer);

        InsuranceProduct product = new InsuranceProduct();
        product.setProductCode(PRODUCT_CODE);
        product.setPolicyName("HealthDekho Test Cover");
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
    void registrationCreatesPolicyAndScheduleAndRejectsDuplicate() throws Exception {
        LocalDate startDate = LocalDate.now().plusDays(1);
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "productCode", PRODUCT_CODE, "startDate", startDate));

        MvcResult result = mockMvc.perform(post("/api/policies")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyNumber").isNotEmpty())
                .andExpect(jsonPath("$.policy.maturityDate").value(startDate.plusMonths(12).minusDays(1).toString()))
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

        mockMvc.perform(get("/api/products/available")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

        @Test
        void availableProductsExcludesAgeIneligibleProducts() throws Exception {
                InsuranceProduct ineligibleProduct = new InsuranceProduct();
                ineligibleProduct.setProductCode("HD-TEST-AGE");
                ineligibleProduct.setPolicyName("Age Restricted Cover");
                ineligibleProduct.setPolicyType(PolicyType.TERM);
                ineligibleProduct.setTermMonths(12);
                ineligibleProduct.setPremiumFrequency(PremiumFrequency.MONTHLY);
                ineligibleProduct.setPremiumAmount(new BigDecimal("100.00"));
                ineligibleProduct.setSumInsured(new BigDecimal("50000.00"));
                ineligibleProduct.setMinEntryAge(40);
                ineligibleProduct.setMaxEntryAge(60);
                ineligibleProduct.setActive(true);
                products.saveAndFlush(ineligibleProduct);

                mockMvc.perform(get("/api/products/available")
                                                .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$", hasSize(1)))
                                .andExpect(jsonPath("$[0].productCode").value(PRODUCT_CODE));
        }

    @Test
    void availableProductsIgnoreUnsupportedDatabasePolicyTypes() throws Exception {
        jdbcTemplate.update("""
                INSERT INTO insurance_product
                    (product_code, policy_name, policy_type, term_months, premium_frequency, premium_amount,
                     sum_insured, min_entry_age, max_entry_age, active)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                "HD-TEST-UNSUPPORTED", "Unsupported Cover", "ACCIDENT", 12, "MONTHLY",
                new BigDecimal("100.00"), new BigDecimal("50000.00"), 0, 120, true);

        Customer customer = customers.findByEmailIgnoreCase(CUSTOMER_EMAIL).orElseThrow();
        assertEquals(List.of(PRODUCT_CODE), productService.eligibleFor(customer, 35).stream()
                .map(InsuranceProduct::getProductCode)
                .toList());
        assertThrows(ApiException.class, () -> productService.requireActive("HD-TEST-UNSUPPORTED"));

        mockMvc.perform(get("/api/products/available")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].productCode").value(PRODUCT_CODE));

        mockMvc.perform(post("/api/recommendations")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "dateOfBirth", LocalDate.now().minusYears(80)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations", hasSize(0)));

        mockMvc.perform(get("/api/policies/registration-preview")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .param("productCode", "HD-TEST-UNSUPPORTED"))
                .andExpect(status().isNotFound());
    }

    @Test
    void healthAndAuthenticationRoutesRespondWithProfiles() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(post("/api/auth/login").with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CUSTOMER_EMAIL))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));

        mockMvc.perform(get("/api/auth/me").with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Test Customer"));

        mockMvc.perform(post("/api/auth/login").with(httpBasic("operator@example.com", "operator-secret")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("OPERATOR"));

        mockMvc.perform(post("/api/auth/login").with(httpBasic(CUSTOMER_EMAIL, "incorrect-password")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "email", CUSTOMER_EMAIL, "password", "incorrect-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is incorrect"));
    }

    @Test
    void signupCreatesCustomerWithEncodedPasswordAndRejectsDuplicateEmail() throws Exception {
        String signup = objectMapper.writeValueAsString(java.util.Map.of(
                "email", "New.Customer@Example.com",
                "password", "secure-password",
                "fullName", "New Customer",
                "dateOfBirth", LocalDate.of(1995, 6, 12),
                "phone", "+91 98765 43210"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.customer@example.com"))
                .andExpect(jsonPath("$.fullName").value("New Customer"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));

        Customer registered = customers.findByEmailIgnoreCase("new.customer@example.com").orElseThrow();
        assertTrue(passwordEncoder.matches("secure-password", registered.getPasswordHash()));

        mockMvc.perform(get("/api/auth/me").with(httpBasic("new.customer@example.com", "secure-password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(registered.getId()));

        String duplicate = objectMapper.writeValueAsString(java.util.Map.of(
                "email", "TEST.CUSTOMER@example.com",
                "password", "another-password",
                "fullName", "Duplicate Customer",
                "dateOfBirth", LocalDate.of(1990, 4, 15),
                "phone", "9876501001"));
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicate))
                .andExpect(status().isConflict());
    }

    @Test
    void signupRejectsInvalidProfileData() throws Exception {
        String signup = objectMapper.writeValueAsString(java.util.Map.of(
                "email", "not-an-email",
                "password", "short",
                "fullName", "New Customer",
                "dateOfBirth", LocalDate.now().plusDays(1),
                "phone", "9876501001"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isBadRequest());
    }

    @Test
    void signupRejectsPasswordExceedingBcryptUtf8Limit() throws Exception {
        String signup = objectMapper.writeValueAsString(java.util.Map.of(
                "email", "utf8.password@example.com",
                "password", "é".repeat(37),
                "fullName", "New Customer",
                "dateOfBirth", LocalDate.of(1995, 6, 12),
                "phone", "9876501001"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isBadRequest());
    }

    @Test
    void policyPreviewMineAndDetailRoutesReturnPolicyData() throws Exception {
        LocalDate startDate = LocalDate.now().plusDays(1);
        mockMvc.perform(get("/api/policies/registration-preview")
                        .param("productCode", PRODUCT_CODE)
                        .param("startDate", startDate.toString())
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligible").value(true))
                .andExpect(jsonPath("$.totalPremiumPayable").value(1200.0));

        String policyNumber = registerPolicy(startDate);
        mockMvc.perform(get("/api/policies/mine").with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].policyNumber").value(policyNumber));

        mockMvc.perform(get("/api/policies/{policyNumber}", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyNumber").value(policyNumber))
                .andExpect(jsonPath("$.productCode").value(PRODUCT_CODE));
    }

    @Test
    void recommendationProviderFailureIsReportedAndRequestIsAudited() throws Exception {
        mockMvc.perform(post("/api/recommendations")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"insuranceGoals\":\"Family protection\",\"preferredTerm\":\"10 years\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").isNotEmpty());

        org.junit.jupiter.api.Assertions.assertEquals(1, recommendationRequests.count());
    }

        @Test
        void recommendationUsesSubmittedDateOfBirthForCalculatedAge() throws Exception {
                LocalDate recommendationDateOfBirth = LocalDate.of(2000, 1, 10);

                mockMvc.perform(post("/api/recommendations")
                                                .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(objectMapper.writeValueAsString(java.util.Map.of(
                                                                "dateOfBirth", recommendationDateOfBirth))))
                                .andExpect(status().isServiceUnavailable());

                org.junit.jupiter.api.Assertions.assertEquals(
                                java.time.Period.between(recommendationDateOfBirth, LocalDate.now()).getYears(),
                                recommendationRequests.findAll().getFirst().getCalculatedAge());
        }

                    @Test
                    void recommendationReturnsEmptyWhenSubmittedAgeHasNoEligibleProducts() throws Exception {
                        mockMvc.perform(post("/api/recommendations")
                                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"dateOfBirth\":\"1950-01-10\"}"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.modelName").value("not-invoked"))
                                .andExpect(jsonPath("$.recommendations", hasSize(0)));
                    }

                    @Test
                    void customerCannotReadAnotherCustomersPolicy() throws Exception {
                        Customer otherCustomer = new Customer();
                        otherCustomer.setEmail("other.customer@example.com");
                        otherCustomer.setPasswordHash(passwordEncoder.encode("other-secret"));
                        otherCustomer.setFullName("Other Customer");
                        otherCustomer.setDateOfBirth(LocalDate.of(1988, 2, 20));
                        otherCustomer.setPhone("9876501002");
                        otherCustomer.setStatus(CustomerStatus.ACTIVE);
                        customers.saveAndFlush(otherCustomer);

                        MvcResult result = mockMvc.perform(post("/api/policies")
                                        .with(httpBasic("other.customer@example.com", "other-secret"))
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                                "productCode", PRODUCT_CODE, "startDate", LocalDate.now().plusDays(1)))))
                                .andExpect(status().isOk())
                                .andReturn();
                        String otherPolicyNumber = objectMapper.readTree(result.getResponse().getContentAsString())
                                .path("policyNumber").asText();

                        mockMvc.perform(get("/api/policies/{policyNumber}", otherPolicyNumber)
                                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                                .andExpect(status().isNotFound());
                    }

    @Test
    void latePaymentIsRecordedWithoutChangingTheScheduledPremiumAndSearchReturnsPolicy() throws Exception {
        String policyNumber = registerPolicy(LocalDate.now().plusDays(1));
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber).orElseThrow();
        PremiumInstallment firstInstallment = installments
                .findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).getFirst();
        firstInstallment.setDueDate(LocalDate.now().minusMonths(2));
        firstInstallment.setGracePeriodEndDate(LocalDate.now().minusMonths(1));
        installments.saveAndFlush(firstInstallment);

        String paymentBody = objectMapper.writeValueAsString(java.util.Map.of(
                "amount", new BigDecimal("20.00"),
                "installmentIds", java.util.List.of(firstInstallment.getId()),
                "paymentMethod", "UPI"));
        mockMvc.perform(post("/api/policies/{policyNumber}/payments", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.penaltyAmount").value(0.0))
                .andExpect(jsonPath("$.transactions", hasSize(1)));

        mockMvc.perform(get("/api/policies/search")
                        .param("policyNumber", policyNumber)
                        .param("dateOfBirth", "1990-04-15")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].policyNumber").value(policyNumber));
    }

    @Test
    void policySummaryReflectsPartialPaymentAgainstScheduledPremium() throws Exception {
        String policyNumber = registerPolicy(LocalDate.now().plusDays(1));
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber).orElseThrow();
        PremiumInstallment firstInstallment = installments
                .findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).getFirst();
        firstInstallment.setDueDate(LocalDate.now().minusMonths(2));
        firstInstallment.setGracePeriodEndDate(LocalDate.now().minusMonths(1));
        installments.saveAndFlush(firstInstallment);

        String paymentBody = objectMapper.writeValueAsString(java.util.Map.of(
                "amount", new BigDecimal("5.00"),
                "installmentIds", java.util.List.of(firstInstallment.getId()),
                "paymentMethod", "UPI"));
        mockMvc.perform(post("/api/policies/{policyNumber}/payments", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentBody))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/policies/{policyNumber}", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingPremium").value(1195.0));
    }

    @Test
    void paymentAboveSelectedOutstandingIsRejected() throws Exception {
        String policyNumber = registerPolicy(LocalDate.now().plusDays(1));
        CustomerPolicy policy = policies.findByPolicyNumberIgnoreCase(policyNumber).orElseThrow();
        PremiumInstallment firstInstallment = installments
                .findByPolicy_IdOrderByInstallmentNumberAsc(policy.getId()).getFirst();
        String paymentBody = objectMapper.writeValueAsString(java.util.Map.of(
                "amount", new BigDecimal("2000.00"),
                "installmentIds", java.util.List.of(firstInstallment.getId()),
                "paymentMethod", "UPI"));

        mockMvc.perform(post("/api/policies/{policyNumber}/payments", policyNumber)
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void operatorCanSearchByCustomerName() throws Exception {
        registerPolicy(LocalDate.now().plusDays(1));

        mockMvc.perform(get("/api/policies/search")
                        .param("customerName", "Test Customer")
                        .with(httpBasic("operator@example.com", "operator-secret")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].customerName").value("Test Customer"));
    }

    @Test
    void policySearchValidatesCriteriaAndReturnsEmptyMatches() throws Exception {
        mockMvc.perform(get("/api/policies/search")
                        .param("dateOfBirth", "1990-04-15")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/policies/search")
                        .param("policyNumber", "HDP-NOT-FOUND")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }



    @Test
    void jwtLoginAuthenticatesBearerRequestsAndRejectsTamperedTokens() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "email", CUSTOMER_EMAIL, "password", CUSTOMER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).path("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(CUSTOMER_EMAIL))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token + "tampered"))
                .andExpect(status().isUnauthorized());

        Instant now = Instant.now();
        String expiredToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder()
                        .subject(CUSTOMER_EMAIL)
                        .issuedAt(now.minusSeconds(7200))
                        .expiresAt(now.minusSeconds(3600))
                        .claim("roles", List.of("ROLE_CUSTOMER"))
                        .build())).getTokenValue();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        MvcResult operatorLogin = mockMvc.perform(post("/api/auth/login")
                        .with(httpBasic("operator@example.com", "operator-secret")))
                .andExpect(status().isOk())
                .andReturn();
        String operatorToken = objectMapper.readTree(operatorLogin.getResponse().getContentAsString())
                .path("token").asText();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("OPERATOR"));
    }

    @Test
    void signupFollowedByLoginIssuesJwtForNewAccount() throws Exception {
        String signup = objectMapper.writeValueAsString(java.util.Map.of(
                "email", "jwt.signup@example.com",
                "password", "secure-password",
                "fullName", "JWT Signup",
                "dateOfBirth", LocalDate.of(1995, 6, 12),
                "phone", "+91 98765 43210"));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("jwt.signup@example.com"));

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "email", "jwt.signup@example.com", "password", "secure-password"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).path("token").asText();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jwt.signup@example.com"));
    }

    private String registerPolicy(LocalDate startDate) throws Exception {
        String request = objectMapper.writeValueAsString(java.util.Map.of(
                "productCode", PRODUCT_CODE, "startDate", startDate));
        MvcResult result = mockMvc.perform(post("/api/policies")
                        .with(httpBasic(CUSTOMER_EMAIL, CUSTOMER_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("policyNumber").asText();
    }
}