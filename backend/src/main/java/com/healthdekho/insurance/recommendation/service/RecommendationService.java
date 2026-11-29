package com.healthdekho.insurance.recommendation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthdekho.insurance.common.dto.ApiException;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.service.ProductService;
import com.healthdekho.insurance.recommendation.dto.RecommendationRequestDto;
import com.healthdekho.insurance.recommendation.dto.RecommendationResult;
import com.healthdekho.insurance.recommendation.dto.RecommendationView;
import com.healthdekho.insurance.recommendation.entity.RecommendationItem;
import com.healthdekho.insurance.recommendation.entity.RecommendationRequest;
import com.healthdekho.insurance.recommendation.repository.RecommendationItemRepository;
import com.healthdekho.insurance.recommendation.repository.RecommendationRequestRepository;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecommendationService {

    private static final String PROMPT_VERSION = "rec-v1";

    private final CustomerService customers;
    private final ProductService products;
    private final RecommendationRequestRepository requests;
    private final RecommendationItemRepository items;
    private final ObjectProvider<ChatClient.Builder> chatClientBuilders;
    private final ObjectMapper objectMapper;
    private final String configuredModel;
    private final String modelVersion;

    public RecommendationService(CustomerService customers, ProductService products,
                                 RecommendationRequestRepository requests, RecommendationItemRepository items,
                                 ObjectProvider<ChatClient.Builder> chatClientBuilders, ObjectMapper objectMapper,
                                 @Value("${spring.ai.model.chat:none}") String configuredProvider,
                                 @Value("${spring.ai.openai.chat.options.model:configured-openai-model}") String openAiModel,
                                 @Value("${spring.ai.azure.openai.chat.options.deployment-name:configured-azure-deployment}") String azureDeployment,
                                 @Value("${spring.ai.bedrock.converse.chat.options.model:configured-bedrock-model}") String bedrockModel,
                                 @Value("${app.ai.model-version:configured}") String modelVersion) {
        this.customers = customers;
        this.products = products;
        this.requests = requests;
        this.items = items;
        this.chatClientBuilders = chatClientBuilders;
        this.objectMapper = objectMapper;
        this.configuredModel = switch (configuredProvider.toLowerCase(Locale.ROOT)) {
            case "openai" -> openAiModel;
            case "azure-openai" -> azureDeployment;
            case "bedrock-converse" -> bedrockModel;
            default -> "configured-chat-model";
        };
        this.modelVersion = modelVersion;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public RecommendationResult recommend(String email, RecommendationRequestDto input) {
        Customer customer = customers.requireByEmail(email);
        java.time.LocalDate dateOfBirth = Optional.ofNullable(input.dateOfBirth())
                .orElse(customer.getDateOfBirth());
        if (dateOfBirth.isAfter(java.time.LocalDate.now())) {
            throw ApiException.badRequest("Date of birth cannot be in the future");
        }
        int age = Period.between(dateOfBirth, java.time.LocalDate.now()).getYears();
        List<InsuranceProduct> eligibleCatalog = products.eligibleFor(customer, age);

        RecommendationRequest request = new RecommendationRequest();
        request.setCustomer(customer);
        request.setInsuranceGoals(cleanGoals(input.insuranceGoals()));
        request.setPreferredTerm(input.preferredTerm());
        request.setPreferredPolicyType(input.preferredPolicyType());
        request.setCalculatedAge(age);
        request.setModelName(eligibleCatalog.isEmpty() ? "not-invoked" : configuredModel);
        request.setModelVersion(eligibleCatalog.isEmpty() ? null : modelVersion);
        request.setPromptVersion(PROMPT_VERSION);
        request = requests.saveAndFlush(request);

        if (eligibleCatalog.isEmpty()) {
            return new RecommendationResult(request.getId(), request.getModelName(), request.getModelVersion(),
                    request.getRequestedAt(), List.of());
        }

        ChatClient.Builder builder;
        try {
            builder = chatClientBuilders.getIfAvailable();
        } catch (RuntimeException resolutionFailure) {
            builder = null;
        }
        if (builder == null) {
            request.setModelName("unavailable");
            request.setModelVersion(null);
            throw ApiException.unavailable("Recommendations are unavailable because no AI provider is configured");
        }

        List<ModelRecommendation> modelRecommendations;
        try {
            modelRecommendations = queryModel(builder, input, age, eligibleCatalog);
        } catch (Exception exception) {
            request.setModelName(configuredModel);
            throw ApiException.unavailable("The recommendation provider could not complete this request");
        }

        Map<String, InsuranceProduct> eligibleByCode = eligibleCatalog.stream()
                .collect(Collectors.toMap(InsuranceProduct::getProductCode, Function.identity()));
        Map<String, ModelRecommendation> uniqueResults = new LinkedHashMap<>();
        modelRecommendations.stream()
                .filter(item -> item.productCode() != null)
                .filter(item -> eligibleByCode.containsKey(item.productCode().trim()))
                .filter(item -> item.reason() != null && !item.reason().isBlank())
                .filter(item -> item.reason().trim().length() <= 2000)
                .filter(item -> normalizeSuitability(item.suitability()) != null)
                .forEach(item -> uniqueResults.putIfAbsent(item.productCode().trim(), item));

        List<RecommendationItem> savedItems = new ArrayList<>();
        int rank = 1;
        for (Map.Entry<String, ModelRecommendation> result : uniqueResults.entrySet()) {
            InsuranceProduct product = eligibleByCode.get(result.getKey());
            RecommendationItem item = new RecommendationItem();
            item.setRequest(request);
            item.setProduct(product);
            item.setRankOrder(rank++);
            item.setRecommendationReason(result.getValue().reason().trim());
            item.setSuitability(normalizeSuitability(result.getValue().suitability()));
            item.setSelectedForRegistration(false);
            savedItems.add(item);
        }
        items.saveAll(savedItems);
        return new RecommendationResult(request.getId(), request.getModelName(), request.getModelVersion(),
                request.getRequestedAt(), savedItems.stream().map(this::view).toList());
    }

    private List<ModelRecommendation> queryModel(ChatClient.Builder builder,
                                                RecommendationRequestDto input, int age,
                                                List<InsuranceProduct> eligibleCatalog) throws Exception {
        Map<String, Object> context = Map.of(
                "age", age,
                "goals", Optional.ofNullable(cleanGoals(input.insuranceGoals())).orElse("not provided"),
                "preferredTerm", Optional.ofNullable(input.preferredTerm()).orElse("not specified"),
                "preferredPolicyType", Optional.ofNullable(input.preferredPolicyType()).map(Enum::name).orElse("not specified"),
                "eligibleProducts", eligibleCatalog.stream().map(product -> Map.of(
                        "productCode", product.getProductCode(),
                        "policyName", product.getPolicyName(),
                        "policyType", product.getPolicyType().name(),
                        "termMonths", product.getTermMonths(),
                        "premiumFrequency", product.getPremiumFrequency().name(),
                        "premiumAmount", product.getPremiumAmount(),
                        "sumInsured", product.getSumInsured())).toList());
        String contextJson = objectMapper.writeValueAsString(context);
        String response = builder.build().prompt()
                .system("Recommend only products listed in the provided eligibleProducts catalog. "
                        + "Never decide legal or financial eligibility. Return JSON only with a recommendations array; "
                        + "each item has productCode, reason (at most 2,000 characters), and suitability "
                        + "(HIGH, MEDIUM, or LOW). Return at most five items.")
                .user(contextJson)
                .call()
                .content();
        JsonNode root = objectMapper.readTree(stripMarkdown(response));
        JsonNode recommendations = root.path("recommendations");
        if (!recommendations.isArray()) {
            throw new IllegalArgumentException("AI response did not contain recommendations");
        }
        List<ModelRecommendation> parsed = new ArrayList<>();
        recommendations.forEach(item -> parsed.add(new ModelRecommendation(
                text(item, "productCode"), text(item, "reason"), text(item, "suitability"))));
        return parsed.stream().limit(5).toList();
    }

    private String stripMarkdown(String response) {
        String trimmed = response == null ? "" : response.trim();
        if (trimmed.startsWith("```")) {
            int firstLine = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstLine >= 0 && lastFence > firstLine) {
                return trimmed.substring(firstLine + 1, lastFence).trim();
            }
        }
        return trimmed;
    }

    private String text(JsonNode node, String field) {
        return node.path(field).isTextual() ? node.path(field).asText() : null;
    }

    private String cleanGoals(String goals) {
        return goals == null || goals.isBlank() ? null : goals.trim();
    }

    private String normalizeSuitability(String suitability) {
        if (suitability == null || suitability.isBlank()) return null;
        String normalized = suitability.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "HIGH", "MEDIUM", "LOW" -> normalized;
            default -> null;
        };
    }

    private RecommendationView view(RecommendationItem item) {
        InsuranceProduct product = item.getProduct();
        return new RecommendationView(item.getId(), product.getProductCode(), product.getPolicyName(),
                product.getPolicyType(), product.getTermMonths(), product.getSumInsured(),
                product.getPremiumFrequency(), product.getPremiumAmount(), item.getRecommendationReason(),
                item.getSuitability());
    }

    private record ModelRecommendation(String productCode, String reason, String suitability) {}
}
