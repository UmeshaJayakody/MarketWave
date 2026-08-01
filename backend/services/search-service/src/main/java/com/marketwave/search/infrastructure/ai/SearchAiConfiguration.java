package com.marketwave.search.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.commons.ai.AiProperties;
import com.marketwave.search.application.port.QueryReader;
import com.marketwave.search.application.port.TextEmbedder;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.List;
import java.util.Optional;

/**
 * Search's AI adapters, or their null objects when no model is configured: then search is
 * keywords and filters, and sentences are read by the rules alone.
 */
@Configuration(proxyBeanMethods = false)
public class SearchAiConfiguration {

    @Bean
    TextEmbedder textEmbedder(ObjectProvider<EmbeddingModel> models, AiGuard guard, AiProperties properties,
                              Environment environment) {
        EmbeddingModel model = models.getIfUnique();
        if (model == null) {
            return new NoEmbeddings();
        }
        return new SpringAiTextEmbedder(model, guard, modelId(environment, model, properties.embeddingDimensions()),
                properties.embeddingDimensions());
    }

    @Bean
    QueryReader queryReader(ObjectProvider<ChatModel> models, AiGuard guard) {
        ChatModel model = models.getIfUnique();
        return model == null ? new NoReader() : new SpringAiQueryReader(ChatClient.create(model), guard);
    }

    /** "ollama:nomic-embed-text", "openai:text-embedding-3-small:768": stored with each vector. */
    static String modelId(Environment environment, EmbeddingModel model, int dimensions) {
        String provider = environment.getProperty("spring.ai.model.embedding", "none");
        return switch (provider) {
            case "ollama" -> "ollama:" + environment.getProperty("spring.ai.ollama.embedding.model");
            case "openai" -> "openai:" + environment.getProperty("spring.ai.openai.embedding.model") + ":" + dimensions;
            default -> model.getClass().getSimpleName();
        };
    }

    /** Null object: no embedding model, so no semantic ranking. */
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

    /** Null object: no chat model, so sentences are read by the rules alone. */
    static final class NoReader implements QueryReader {

        @Override
        public boolean available() {
            return false;
        }

        @Override
        public Optional<Reading> read(String query) {
            return Optional.empty();
        }
    }
}
