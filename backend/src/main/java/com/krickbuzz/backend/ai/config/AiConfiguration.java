package com.krickbuzz.backend.ai.config;

import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.SpringAiProvider;
import com.krickbuzz.backend.ai.service.AiRouter;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfiguration {
    /** Builds Gemini, Groq, and the provider-independent fallback router. */
    @Bean
    AiRouter aiRouter(MeterRegistry metrics,
            @Value("${GEMINI_API_KEY:}") String geminiKey,
            @Value("${GROQ_API_KEY:}") String groqKey,
            @Value("${ai.primary-provider}") String primaryProvider,
            @Value("${ai.gemini.model}") String geminiModel,
            @Value("${ai.groq.model}") String groqModel,
            @Value("${ai.fallback-enabled}") boolean fallbackEnabled,
            @Value("${ai.response-timeout}") Duration responseTimeout,
            @Value("${ai.circuit-failure-threshold}") int failureThreshold,
            @Value("${ai.circuit-open-duration}") Duration openDuration) {
        if (!"gemini".equalsIgnoreCase(primaryProvider)) {
            throw new IllegalArgumentException("Only gemini is supported as the primary provider");
        }
        AiProvider gemini = missingOrModel("gemini", geminiKey, () -> {
            Client client = Client.builder().apiKey(geminiKey)
                    .httpOptions(HttpOptions.builder().apiVersion("v1beta").timeout((int) responseTimeout.toMillis()).build()).build();
            return GoogleGenAiChatModel.builder().genAiClient(client)
                    .options(GoogleGenAiChatOptions.builder().model(geminiModel).build()).build();
        });
        AiProvider groq = missingOrModel("groq", groqKey, () ->
                OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                        .apiKey(groqKey).baseUrl("https://api.groq.com/openai/v1")
                        .model(groqModel).timeout(responseTimeout).maxRetries(0).build()).build());
        return new AiRouter(gemini, groq, fallbackEnabled, failureThreshold, openDuration, metrics);
    }

    /** Substitutes a safe failing adapter when a provider has no key. */
    private AiProvider missingOrModel(String name, String key, java.util.function.Supplier<org.springframework.ai.chat.model.ChatModel> model) {
        if (key == null || key.isBlank()) return new AiProvider() {
            public String name() { return name; }
            public String complete(String prompt) { throw new AiProviderException(false, new IllegalStateException("Provider key unavailable")); }
        };
        return new SpringAiProvider(name, model.get());
    }

    /** Isolates commentary generation from match simulation. */
    @Bean(destroyMethod = "close")
    Executor commentaryExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
