package com.healthdekho.insurance.recommendation.config;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RecommendationAiConfiguration {

    private static final String PROMPT_VERSION = "rec-v1";
    private static final String SYSTEM_PROMPT = "Recommend only products listed in the provided eligibleProducts catalog. "
            + "Never decide legal or financial eligibility. Return JSON only with a recommendations array; "
            + "each item has productCode, reason (at most 2,000 characters), and suitability "
            + "(HIGH, MEDIUM, or LOW). Return at most five items.";

    @Bean
    RecommendationAiSettings recommendationAiSettings(
            @Value("${spring.ai.model.chat:none}") String configuredProvider,
            @Value("${spring.ai.openai.chat.options.model:configured-openai-model}") String openAiModel,
            @Value("${spring.ai.azure.openai.chat.options.deployment-name:configured-azure-deployment}") String azureDeployment,
            @Value("${spring.ai.bedrock.converse.chat.options.model:configured-bedrock-model}") String bedrockModel,
            @Value("${app.ai.model-version:configured}") String modelVersion) {
        String configuredModel = switch (configuredProvider.toLowerCase(Locale.ROOT)) {
            case "openai" -> openAiModel;
            case "azure-openai" -> azureDeployment;
            case "bedrock-converse" -> bedrockModel;
            default -> "configured-chat-model";
        };
        return new RecommendationAiSettings(configuredModel, modelVersion, PROMPT_VERSION, SYSTEM_PROMPT);
    }

    public record RecommendationAiSettings(
            String modelName,
            String modelVersion,
            String promptVersion,
            String systemPrompt) {}
}
