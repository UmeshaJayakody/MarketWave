package com.marketwave.assistant.infrastructure.ai;

import com.marketwave.assistant.application.AssistantProperties;
import com.marketwave.assistant.application.port.AnswerModel;
import com.marketwave.assistant.application.port.TextEmbedder;
import com.marketwave.assistant.domain.AnswerPart;
import com.marketwave.assistant.infrastructure.tools.AccountTools;
import com.marketwave.assistant.infrastructure.tools.MarketplaceTools;
import com.marketwave.commons.ai.AiGuard;
import com.marketwave.commons.ai.AiProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The assistant's model adapters, or null objects when no model is configured: then every
 * answer is an offline one (vehicles matching the words, and the closest help).
 */
@Configuration(proxyBeanMethods = false)
public class AssistantAiConfiguration {

    @Bean
    AnswerModel answerModel(ObjectProvider<ChatModel> models, AiGuard guard, MarketplaceTools marketplace, AccountTools account,
                            Environment environment, AssistantProperties properties) {
        ChatModel model = models.getIfUnique();
        if (model == null) {
            return new NoModel();
        }
        return new SpringAiAnswerModel(ChatClient.create(model), guard, marketplace, account, chatModelId(environment, model),
                properties);
    }

    @Bean
    TextEmbedder textEmbedder(ObjectProvider<EmbeddingModel> models, AiGuard guard, AiProperties properties,
                              Environment environment) {
        EmbeddingModel model = models.getIfUnique();
        if (model == null) {
            return new NoEmbeddings();
        }
        return new SpringAiTextEmbedder(model, guard, embeddingModelId(environment, model, properties.embeddingDimensions()),
                properties.embeddingDimensions());
    }

    /** "ollama:qwen2.5:1.5b", "openai:openai/gpt-4.1-mini": kept with each answer. */
    static String chatModelId(Environment environment, ChatModel model) {
        String provider = environment.getProperty("spring.ai.model.chat", "none");
        return switch (provider) {
            case "ollama" -> "ollama:" + environment.getProperty("spring.ai.ollama.chat.model");
            case "openai" -> "openai:" + environment.getProperty("spring.ai.openai.chat.model");
            default -> model.getClass().getSimpleName();
        };
    }

    /** "ollama:nomic-embed-text", "openai:text-embedding-3-small:768": kept with each vector. */
    static String embeddingModelId(Environment environment, EmbeddingModel model, int dimensions) {
        String provider = environment.getProperty("spring.ai.model.embedding", "none");
        return switch (provider) {
            case "ollama" -> "ollama:" + environment.getProperty("spring.ai.ollama.embedding.model");
            case "openai" -> "openai:" + environment.getProperty("spring.ai.openai.embedding.model") + ":" + dimensions;
            default -> model.getClass().getSimpleName();
        };
    }

    /** Null object: no chat model, so answers are offline ones. */
    static final class NoModel implements AnswerModel {

        @Override
        public boolean available() {
            return false;
        }

        @Override
        public String id() {
            return "none";
        }

        @Override
        public Flux<AnswerPart> answer(Prompt prompt, Supplier<Flux<AnswerPart>> offline) {
            return offline.get();
        }
    }

    /** Null object: no embedding model, so help is found by its words. */
    static final class NoEmbeddings implements TextEmbedder {

        @Override
        public Optional<String> model() {
            return Optional.empty();
        }

        @Override
        public Optional<float[]> embedQuery(String text) {
            return Optional.empty();
        }

        @Override
        public Optional<List<float[]>> embedDocuments(List<String> texts) {
            return Optional.empty();
        }
    }
}
