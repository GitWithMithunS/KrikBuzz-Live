package com.krickbuzz.backend.ai.provider;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;

public record SpringAiProvider(String name, ChatModel model) implements AiProvider {
    /** Calls a Spring AI model and classifies retryable failures. */
    @Override
    public String complete(String prompt) {
        try {
            var response = model.call(new Prompt(prompt));
            var result = response == null ? null : response.getResult();
            var text = result == null ? null : result.getOutput().getText();
            if (text == null || text.isBlank()) throw new IllegalStateException("Empty AI response");
            return text.trim();
        } catch (RuntimeException error) {
            String message = String.valueOf(error.getMessage()).toLowerCase();
            boolean transientFailure = !(message.contains("401") || message.contains("403") || message.contains("400") || message.contains("invalid api key"));
            throw new AiProviderException(transientFailure, error);
        }
    }
}
