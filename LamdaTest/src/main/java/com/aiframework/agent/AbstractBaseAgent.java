package com.aiframework.agent;

import com.aiframework.llm.LlmService;
import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.LlmRequest;
import com.aiframework.model.LlmResponse;
import com.aiframework.utils.PromptLoader;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import java.util.Map;
import java.util.Optional;

@Slf4j
public abstract class AbstractBaseAgent implements Agent {

    @Autowired
    protected LlmService llmService;

    @Autowired
    protected PromptLoader promptLoader;

    @Autowired
    @Qualifier("objectMapper")
    protected ObjectMapper objectMapper;

    protected LlmResponse callLlm(String systemPrompt, String userPrompt) {
        LlmRequest request = LlmRequest.builder()
                .systemPrompt(systemPrompt)
                .userPrompt(userPrompt)
                .build();
        return llmService.complete(request);
    }

    protected LlmResponse callLlm(String promptName, Map<String, String> variables) {
        String prompt = promptLoader.load(promptName, variables);
        return callLlm("You are a production QA AI assistant. Respond only with valid JSON.", prompt);
    }

    protected <T> Optional<T> parseJson(String content, Class<T> type) {
        try {
            String cleaned = extractJson(content);
            return Optional.of(objectMapper.readValue(cleaned, type));
        } catch (Exception e) {
            log.error("Failed to parse LLM JSON response as {}: {}", type.getSimpleName(), e.getMessage());
            log.debug("Raw content: {}", content);
            return Optional.empty();
        }
    }

    protected <T> Optional<T> parseJson(String content, TypeReference<T> type) {
        try {
            String cleaned = extractJson(content);
            return Optional.of(objectMapper.readValue(cleaned, type));
        } catch (Exception e) {
            log.error("Failed to parse LLM JSON response: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private String extractJson(String content) {
        if (content == null) return "{}";
        String trimmed = content.trim();
        // Strip markdown code fences if the LLM wrapped the JSON
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('\n') + 1;
            int end = trimmed.lastIndexOf("```");
            if (start > 0 && end > start) {
                trimmed = trimmed.substring(start, end).trim();
            }
        }
        return trimmed;
    }

    @Override
    public boolean canHandle(AgentContext context) {
        return context.getAgentType() != null &&
                getSupportedType() != null &&
                getSupportedType() == context.getAgentType();
    }

    @Override
    public AgentResult execute(AgentContext context) {
        log.info("[{}] Agent '{}' executing for test '{}'",
                context.getCorrelationId(), getName(), context.getTestName());
        try {
            return doExecute(context);
        } catch (Exception e) {
            log.error("[{}] Agent '{}' threw unexpected exception", context.getCorrelationId(), getName(), e);
            return AgentResult.failure(getName() + " failed: " + e.getMessage());
        }
    }

    protected abstract AgentType getSupportedType();

    protected abstract AgentResult doExecute(AgentContext context);
}
