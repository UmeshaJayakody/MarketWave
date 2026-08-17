package com.marketwave.commons.ai;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.DefaultPropertiesPropertySource;
import org.springframework.core.env.ConfigurableEnvironment;

import java.util.Map;

/**
 * Model settings shared by every service that uses AI, as lowest-precedence defaults.
 * <p>
 * Everything is off unless switched on: {@code AI_CHAT_PROVIDER} and
 * {@code AI_EMBEDDING_PROVIDER} take {@code ollama}, {@code openai} (or any OpenAI-compatible
 * API, with {@code SPRING_AI_OPENAI_BASE_URL}) or {@code none}. With none, services use their
 * fallbacks, so the whole platform runs, and its tests pass, without a model.
 */
public class AiDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        DefaultPropertiesPropertySource.addOrMerge(Map.ofEntries(
                Map.entry("spring.ai.model.chat", "${AI_CHAT_PROVIDER:none}"),
                Map.entry("spring.ai.model.embedding", "${AI_EMBEDDING_PROVIDER:none}"),
                // How long an interactive call may take before its fallback answers.
                Map.entry("marketwave.ai.timeout", "${AI_TIMEOUT:4s}"),
                // Never used: without these the OpenAI starter would want an API key for them.
                Map.entry("spring.ai.model.image", "none"),
                Map.entry("spring.ai.model.audio.speech", "none"),
                Map.entry("spring.ai.model.audio.transcription", "none"),
                Map.entry("spring.ai.model.moderation", "none"),
                // Callers build their own ChatClient, and only when a chat model exists.
                Map.entry("spring.ai.chat.client.enabled", "false"),
                // AiGuard decides about failures; Spring AI's own retries would outlast its timeouts.
                Map.entry("spring.ai.retry.max-attempts", "1"),

                Map.entry("spring.ai.ollama.base-url", "${OLLAMA_BASE_URL:http://localhost:11434}"),
                Map.entry("spring.ai.ollama.chat.model", "${OLLAMA_CHAT_MODEL:qwen2.5:1.5b}"),
                Map.entry("spring.ai.ollama.chat.temperature", "0.1"),
                Map.entry("spring.ai.ollama.embedding.model", "${OLLAMA_EMBEDDING_MODEL:nomic-embed-text}"),
                // Models are pulled once (deploy/compose: the ai profile), not at every start.
                Map.entry("spring.ai.ollama.init.pull-model-strategy", "never"),

                Map.entry("spring.ai.openai.api-key", "${OPENAI_API_KEY:not-configured}"),
                Map.entry("spring.ai.openai.chat.model", "${OPENAI_CHAT_MODEL:gpt-4.1-mini}"),
                Map.entry("spring.ai.openai.chat.temperature", "0.1"),
                Map.entry("spring.ai.openai.embedding.model", "${OPENAI_EMBEDDING_MODEL:text-embedding-3-small}"),
                // Same size as the stored vectors, whichever provider made them.
                Map.entry("spring.ai.openai.embedding.dimensions", "${marketwave.ai.embedding-dimensions}"),
                Map.entry("marketwave.ai.embedding-dimensions", "${AI_EMBEDDING_DIMENSIONS:768}")
        ), environment.getPropertySources());
    }
}
