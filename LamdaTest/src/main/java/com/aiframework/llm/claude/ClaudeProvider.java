package com.aiframework.llm.claude;

import com.aiframework.config.FrameworkProperties;
import com.aiframework.llm.LlmProvider;
import com.aiframework.model.LlmRequest;
import com.aiframework.model.LlmResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ClaudeProvider implements LlmProvider {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final String ANTHROPIC_VERSION = "2023-06-01";

    private final FrameworkProperties.LlmProperties.ClaudeProperties props;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public ClaudeProvider(FrameworkProperties frameworkProperties, ObjectMapper objectMapper) {
        this.props = frameworkProperties.getLlm().getClaude();
        this.objectMapper = objectMapper;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .readTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .writeTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .build();
    }

    @Override
    public String getProviderName() {
        return "claude";
    }

    @Override
    public boolean isAvailable() {
        return props.getApiKey() != null && !props.getApiKey().isBlank();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        try {
            List<ClaudeRequest.Message> messages = buildMessages(request);
            String systemPrompt = request.getSystemPrompt();

            ClaudeRequest claudeRequest = ClaudeRequest.builder()
                    .model(props.getModel())
                    .messages(messages)
                    .system(systemPrompt)
                    .maxTokens(request.getMaxTokens() > 0 ? request.getMaxTokens() : props.getMaxTokens())
                    .temperature(request.getTemperature() > 0 ? request.getTemperature() : props.getTemperature())
                    .build();

            String json = objectMapper.writeValueAsString(claudeRequest);
            log.debug("Claude request to model {}: {} chars", props.getModel(), json.length());

            Request httpRequest = new Request.Builder()
                    .url(props.getBaseUrl() + "/v1/messages")
                    .header("x-api-key", props.getApiKey())
                    .header("anthropic-version", ANTHROPIC_VERSION)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(json, JSON))
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("Claude HTTP {}: {}", response.code(), body);
                    return LlmResponse.failure("Claude error " + response.code() + ": " + body);
                }
                ClaudeResponse parsed = objectMapper.readValue(body, ClaudeResponse.class);
                return LlmResponse.builder()
                        .success(true)
                        .content(parsed.getContent())
                        .model(parsed.getModel())
                        .promptTokens(parsed.getUsage() != null ? parsed.getUsage().getInputTokens() : 0)
                        .completionTokens(parsed.getUsage() != null ? parsed.getUsage().getOutputTokens() : 0)
                        .build();
            }
        } catch (IOException e) {
            log.error("Claude call failed", e);
            return LlmResponse.failure("Claude IO error: " + e.getMessage());
        }
    }

    private List<ClaudeRequest.Message> buildMessages(LlmRequest request) {
        if (request.getMessages() != null && !request.getMessages().isEmpty()) {
            return request.getMessages().stream()
                    .filter(m -> !"system".equals(m.getRole()))
                    .map(m -> ClaudeRequest.Message.builder()
                            .role(m.getRole())
                            .content(m.getContent())
                            .build())
                    .collect(Collectors.toList());
        }
        List<ClaudeRequest.Message> messages = new ArrayList<>();
        if (request.getUserPrompt() != null) {
            messages.add(ClaudeRequest.Message.builder().role("user").content(request.getUserPrompt()).build());
        }
        return messages;
    }
}
