package com.krickbuzz.backend.ai.config;

import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import com.krickbuzz.backend.ai.provider.SpringAiProvider;
import com.krickbuzz.backend.ai.service.AiRouter;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import com.google.genai.types.ClientOptions;
import com.openai.core.Timeout;
import okhttp3.OkHttpClient;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Configuration
public class AiConfiguration {
    private static final Logger log = LoggerFactory.getLogger(AiConfiguration.class);
    /** Builds Gemini, Groq, and the provider-independent fallback router. */
    @Bean
    AiRouter aiRouter(MeterRegistry metrics,
            @Value("${GEMINI_API_KEY:}") String geminiKey,
            @Value("${GROQ_API_KEY:}") String groqKey,
            @Value("${ai.primary-provider}") String primaryProvider,
            @Value("${ai.gemini.model}") String geminiModel,
            @Value("${ai.groq.model}") String groqModel,
            @Value("${ai.fallback-enabled}") boolean fallbackEnabled,
            @Value("${ai.connect-timeout}") Duration connectTimeout,
            @Value("${ai.response-timeout}") Duration responseTimeout,
            @Value("${ai.circuit-failure-threshold}") int failureThreshold,
            @Value("${ai.circuit-open-duration}") Duration openDuration) {
        if (!"gemini".equalsIgnoreCase(primaryProvider)) {
            throw new IllegalArgumentException("Only gemini is supported as the primary provider");
        }
        if (connectTimeout.isNegative() || connectTimeout.isZero()
                || responseTimeout.isNegative() || responseTimeout.isZero())
            throw new IllegalArgumentException("AI timeouts must be positive");
        log.info("AI providers configured: Gemini key present={}, Groq key present={}, fallback enabled={}",
                geminiKey != null && !geminiKey.isBlank(), groqKey != null && !groqKey.isBlank(), fallbackEnabled);
        AiProvider gemini = geminiProvider(geminiKey, geminiModel, connectTimeout, responseTimeout);
        AiProvider groq = groqProvider(groqKey, groqModel, connectTimeout, responseTimeout);
        return new AiRouter(gemini, groq, fallbackEnabled, failureThreshold, openDuration, metrics);
    }

    /** Builds the same Gemini adapter for production and opt-in connectivity checks. */
    AiProvider geminiProvider(String geminiKey, String geminiModel, Duration connectTimeout, Duration responseTimeout) {
        return missingOrModel("gemini", geminiKey, () -> {
            Client client = Client.builder().apiKey(geminiKey)
                    .clientOptions(ClientOptions.builder().customHttpClient(new OkHttpClient.Builder()
                            .connectTimeout(connectTimeout).callTimeout(responseTimeout).build()).build())
                    .httpOptions(HttpOptions.builder().apiVersion("v1beta")
                            .timeout((int) responseTimeout.toMillis())
                            .retryOptions(HttpRetryOptions.builder().attempts(1).build()).build()).build();
            return GoogleGenAiChatModel.builder().genAiClient(client)
                    .options(GoogleGenAiChatOptions.builder().model(geminiModel).build()).build();
        });
    }

    /** Builds the same Groq adapter for production and opt-in connectivity checks. */
    AiProvider groqProvider(String groqKey, String groqModel, Duration connectTimeout, Duration responseTimeout) {
        return missingOrModel("groq", groqKey, () ->
                OpenAiChatModel.builder().options(OpenAiChatOptions.builder()
                        .apiKey(groqKey).baseUrl("https://api.groq.com/openai/v1")
                        .model(groqModel).timeout(responseTimeout).maxRetries(0).build())
                        .httpClientBuilderCustomizer(builder -> builder.timeout(Timeout.builder()
                                .connect(connectTimeout).read(responseTimeout).write(responseTimeout)
                                .request(responseTimeout).build())).build());
    }

    /** Substitutes a safe failing adapter when a provider has no key. */
    private AiProvider missingOrModel(String name, String key, java.util.function.Supplier<org.springframework.ai.chat.model.ChatModel> model) {
        if (key == null || key.isBlank()) return new AiProvider() {
            public String name() { return name; }
            public String complete(AiRequest request) { throw new AiProviderException(false, new IllegalStateException("Provider key unavailable")); }
        };
        return new SpringAiProvider(name, model.get());
    }

    /** Isolates commentary generation from match simulation. */
    @Bean(destroyMethod = "close")
    Executor commentaryExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
