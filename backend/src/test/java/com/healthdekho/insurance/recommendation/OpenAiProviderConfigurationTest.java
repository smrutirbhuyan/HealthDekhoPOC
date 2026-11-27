package com.healthdekho.insurance.recommendation;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
        "spring.ai.model.chat=openai",
        "spring.ai.openai.api-key=test-key",
        "spring.ai.openai.chat.options.model=test-model",
        "app.operator.email=operator@example.com",
        "app.operator.password=operator-secret"
})
@ActiveProfiles("test")
class OpenAiProviderConfigurationTest {

    @Autowired
    private ObjectProvider<ChatClient.Builder> chatClientBuilders;

    @Test
    void openAiProviderProvidesChatClientBuilderWithoutCallingProvider() {
        assertNotNull(chatClientBuilders.getIfAvailable());
    }
}