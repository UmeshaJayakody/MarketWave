package com.marketwave.search.infrastructure.ai;

import com.marketwave.commons.ai.AiGuard;
import com.marketwave.commons.ai.AiProperties;
import com.marketwave.search.application.port.ComparisonWriter;
import com.marketwave.search.application.port.QueryReader;
import com.marketwave.search.application.port.TextEmbedder;
import com.marketwave.search.domain.compare.WriteUp;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.time.Duration;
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

    @Bean
    ComparisonWriter comparisonWriter(ObjectProvider<ChatModel> models, AiGuard guard, Environment environment,
                                      @Value("${marketwave.search.compare.write-timeout:PT2M}") Duration timeout) {
        ChatModel model = models.getIfUnique();
        return model == null ? new NoWriter()
                : new SpringAiComparisonWriter(ChatClient.create(model), guard, chatModelId(environment, model), timeout);
    }

    /** "ollama:qwen2.5:1.5b", "openai:gpt-4o-mini": stored with each write-up. */
    static String chatModelId(Environment environment, ChatModel model) {
        String provider = environment.getProperty("spring.ai.model.chat", "none");
        return switch (provider) {
            case "ollama" -> "ollama:" + environment.getProperty("spring.ai.ollama.chat.model");
            case "openai" -> "openai:" + environment.getProperty("spring.ai.openai.chat.model");
            default -> model.getClass().getSimpleName();
        };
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

    /** Null object: no chat model, so comparisons are the facts and their differences only. */
    static final class NoWriter implements ComparisonWriter {

        @Override
        public boolean available() {
            return false;
        }

        @Override
        public String model() {
            return "none";
        }

        @Override
        public Optional<WriteUp> write(String brief) {
            return Optional.empty();
        }
    }
}
