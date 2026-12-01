package com.healthdekho.insurance.recommendation.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.healthdekho.insurance.common.dto.ApiException;
import com.healthdekho.insurance.customer.entity.Customer;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.product.entity.InsuranceProduct;
import com.healthdekho.insurance.product.service.ProductService;
import com.healthdekho.insurance.recommendation.config.RecommendationAiConfiguration.RecommendationAiSettings;
import com.healthdekho.insurance.recommendation.dto.RecommendationRequestDto;
import com.healthdekho.insurance.recommendation.dto.RecommendationResult;
import com.healthdekho.insurance.recommendation.dto.RecommendationView;
import com.healthdekho.insurance.recommendation.entity.RecommendationItem;
import com.healthdekho.insurance.recommendation.entity.RecommendationRequest;
import com.healthdekho.insurance.recommendation.repository.RecommendationItemRepository;
import com.healthdekho.insurance.recommendation.repository.RecommendationRequestRepository;
import java.time.LocalDate;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecommendationService {

    private final CustomerService customers;
    private final ProductService products;
    private final RecommendationRequestRepository requests;
    private final RecommendationItemRepository items;
    private final ObjectProvider<ChatClient.Builder> chatClientBuilders;
    private final ObjectMapper objectMapper;
    private final RecommendationAiSettings aiSettings;

    public RecommendationService(CustomerService customers, ProductService products,
                                 RecommendationRequestRepository requests, RecommendationItemRepository items,
                                 ObjectProvider<ChatClient.Builder> chatClientBuilders, ObjectMapper objectMapper,
                                 RecommendationAiSettings aiSettings) {
        this.customers = customers;
        this.products = products;
        this.requests = requests;
        this.items = items;
        this.chatClientBuilders = chatClientBuilders;
        this.objectMapper = objectMapper;
        this.aiSettings = aiSettings;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public RecommendationResult recommend(String email, RecommendationRequestDto input) {
        Customer customer = customers.requireByEmail(email);
        int age = calculateAge(input, customer);
        List<InsuranceProduct> eligibleCatalog = products.eligibleFor(customer, age);
        RecommendationRequest request = saveRequest(customer, input, age, eligibleCatalog);

        if (eligibleCatalog.isEmpty()) {
            return result(request, List.of());
        }

        ChatClient.Builder builder = requireChatClientBuilder(request);
        List<ModelRecommendation> modelRecommendations =
                queryModelSafely(builder, input, age, eligibleCatalog, request);
        List<RecommendationItem> savedItems = saveRecommendations(request, eligibleCatalog, modelRecommendations);
        return result(request, savedItems);
    }

    private int calculateAge(RecommendationRequestDto input, Customer customer) {
        LocalDate dateOfBirth = Optional.ofNullable(input.dateOfBirth()).orElse(customer.getDateOfBirth());
        if (dateOfBirth.isAfter(LocalDate.now())) {
            throw ApiException.badRequest("Date of birth cannot be in the future");
        }
        return Period.between(dateOfBirth, LocalDate.now()).getYears();
    }

    private RecommendationRequest saveRequest(Customer customer, RecommendationRequestDto input, int age,
                                               List<InsuranceProduct> eligibleCatalog) {
        RecommendationRequest request = new RecommendationRequest();
        request.setCustomer(customer);
        request.setInsuranceGoals(cleanGoals(input.insuranceGoals()));
        request.setPreferredTerm(input.preferredTerm());
        request.setPreferredPolicyType(input.preferredPolicyType());
        request.setCalculatedAge(age);
        request.setModelName(eligibleCatalog.isEmpty() ? "not-invoked" : aiSettings.modelName());
        request.setModelVersion(eligibleCatalog.isEmpty() ? null : aiSettings.modelVersion());
        request.setPromptVersion(aiSettings.promptVersion());
        return requests.saveAndFlush(request);
    }

    private ChatClient.Builder requireChatClientBuilder(RecommendationRequest request) {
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
        return builder;
    }

    private List<ModelRecommendation> queryModelSafely(ChatClient.Builder builder,
                                                       RecommendationRequestDto input, int age,
                                                       List<InsuranceProduct> eligibleCatalog,
                                                       RecommendationRequest request) {
        try {
            return queryModel(builder, input, age, eligibleCatalog);
        } catch (Exception exception) {
            request.setModelName(aiSettings.modelName());
            throw ApiException.unavailable("The recommendation provider could not complete this request");
        }
    }

    private List<RecommendationItem> saveRecommendations(RecommendationRequest request,
                                                         List<InsuranceProduct> eligibleCatalog,
                                                         List<ModelRecommendation> modelRecommendations) {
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
        return savedItems;
    }

    private List<ModelRecommendation> queryModel(ChatClient.Builder builder,
                                                RecommendationRequestDto input, int age,
                                                List<InsuranceProduct> eligibleCatalog) throws Exception {
        Map<String, Object> context = modelContext(input, age, eligibleCatalog);
        String contextJson = objectMapper.writeValueAsString(context);
        String response = builder.build().prompt()
                .system(aiSettings.systemPrompt())
                .user(contextJson)
                .call()
                .content();
        return parseRecommendations(response);
    }

    private Map<String, Object> modelContext(RecommendationRequestDto input, int age,
                                             List<InsuranceProduct> eligibleCatalog) {
        return Map.of(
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
    }

    private List<ModelRecommendation> parseRecommendations(String response) throws Exception {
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

    private RecommendationResult result(RecommendationRequest request, List<RecommendationItem> items) {
        return new RecommendationResult(request.getId(), request.getModelName(), request.getModelVersion(),
                request.getRequestedAt(), items.stream().map(this::view).toList());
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
