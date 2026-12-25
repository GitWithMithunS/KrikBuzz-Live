package com.krickbuzz.backend.ai.provider;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import java.util.List;

public record SpringAiProvider(String name, ChatModel model) implements AiProvider {
    private static final ToolCallingManager MATCH_TOOL_MANAGER = ToolCallingManager.builder()
            .maxCallsPerTool(2).maxTotalToolCalls(6).build();

    /** Calls a Spring AI model and classifies retryable failures. */
    @Override
    public String complete(AiRequest request) {
        try {
            if (request.tools() != null) {
                String answer = ChatClient.builder(model).defaultAdvisors(ToolCallingAdvisor.builder()
                        .toolCallingManager(MATCH_TOOL_MANAGER).build()).build().prompt()
                        .system(request.system()).user(request.user())
                        .tools(request.tools()).call().content();
                if (answer == null || answer.isBlank()) throw new IllegalStateException("Empty AI response");
                return answer.trim();
            }
            var response = model.call(new Prompt(List.of(
                    new SystemMessage(request.system()), new UserMessage(request.user()))));
            var result = response == null ? null : response.getResult();
            var text = result == null ? null : result.getOutput().getText();
            if (text == null || text.isBlank()) throw new IllegalStateException("Empty AI response");
            return text.trim();
        } catch (RuntimeException error) {
            throw new AiProviderException(error);
        }
    }
}
