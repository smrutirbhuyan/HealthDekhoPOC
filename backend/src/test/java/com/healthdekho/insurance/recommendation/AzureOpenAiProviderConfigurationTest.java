package com.healthdekho.insurance.recommendation;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
        "spring.ai.model.chat=azure-openai",
        "spring.ai.azure.openai.api-key=test-key",
        "spring.ai.azure.openai.endpoint=https://example.openai.azure.com",
        "spring.ai.azure.openai.chat.options.deployment-name=test-deployment",
        "app.operator.email=operator@example.com",
        "app.operator.password=operator-secret"
})
@ActiveProfiles("test")
class AzureOpenAiProviderConfigurationTest {

    @Autowired
    private ObjectProvider<ChatClient.Builder> chatClientBuilders;

    @Test
    void azureOpenAiProviderProvidesChatClientBuilderWithoutCallingProvider() {
        assertNotNull(chatClientBuilders.getIfAvailable());
    }
}