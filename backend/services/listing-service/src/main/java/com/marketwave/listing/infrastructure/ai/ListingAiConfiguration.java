package com.marketwave.listing.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.listing.application.port.DescriptionWriter;
import com.marketwave.listing.application.port.ScamScreen;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Optional;

/**
 * The listing assistant's model-backed adapters, or null objects without a chat model: then
 * descriptions come from the template and moderation runs on its rules alone.
 */
@Configuration(proxyBeanMethods = false)
public class ListingAiConfiguration {

    @Bean
    DescriptionWriter descriptionWriter(ObjectProvider<ChatModel> models, AiGuard guard) {
        ChatModel model = models.getIfUnique();
        return model == null ? facts -> Optional.empty() : new SpringAiDescriptionWriter(ChatClient.create(model), guard);
    }

    @Bean
    ScamScreen scamScreen(ObjectProvider<ChatModel> models, AiGuard guard) {
        ChatModel model = models.getIfUnique();
        return model == null ? ad -> Optional.empty() : new SpringAiScamScreen(ChatClient.create(model), guard);
    }
}
