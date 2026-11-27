package com.healthdekho.insurance.recommendation;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
    "spring.ai.model.chat=bedrock-converse",
    "BEDROCK_CONVERSE_MODEL=amazon.nova-micro-v1:0",
        "app.operator.email=operator@example.com",
        "app.operator.password=operator-secret"
})
@ActiveProfiles({"dev", "test"})
class BedrockProviderConfigurationTest {

    @Autowired
    private ObjectProvider<ChatClient.Builder> chatClientBuilders;

    @Test
    void bedrockConverseProvidesChatClientBuilderWithoutCallingAws() {
        assertNotNull(chatClientBuilders.getIfAvailable());
    }
}