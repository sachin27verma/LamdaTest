package com.aiframework.llm.openai;

import com.aiframework.config.FrameworkProperties;
import com.aiframework.llm.LlmProvider;
import com.aiframework.model.LlmRequest;
import com.aiframework.model.LlmResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Component
public class OpenAiProvider implements LlmProvider {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final FrameworkProperties.LlmProperties.OpenAiProperties props;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public OpenAiProvider(FrameworkProperties frameworkProperties, ObjectMapper objectMapper) {
        this.props = frameworkProperties.getLlm().getOpenai();
        this.objectMapper = objectMapper;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .readTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .writeTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .build();
    }

    @Override
    public String getProviderName() {
        return "openai";
    }

    @Override
    public boolean isAvailable() {
        return props.getApiKey() != null && !props.getApiKey().isBlank();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        try {
            List<OpenAiChatRequest.Message> messages = buildMessages(request);

            OpenAiChatRequest chatRequest = OpenAiChatRequest.builder()
                    .model(props.getModel())
                    .messages(messages)
                    .temperature(request.getTemperature() > 0 ? request.getTemperature() : props.getTemperature())
                    .maxTokens(request.getMaxTokens() > 0 ? request.getMaxTokens() : props.getMaxTokens())
                    .build();

            String json = objectMapper.writeValueAsString(chatRequest);
            log.debug("OpenAI request to model {}: {} chars", props.getModel(), json.length());

            Request httpRequest = new Request.Builder()
                    .url(props.getBaseUrl() + "/chat/completions")
                    .header("Authorization", "Bearer " + props.getApiKey())
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(json, JSON))
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("OpenAI HTTP {}: {}", response.code(), body);
                    return LlmResponse.failure("OpenAI error " + response.code() + ": " + body);
                }
                OpenAiChatResponse parsed = objectMapper.readValue(body, OpenAiChatResponse.class);
                return LlmResponse.builder()
                        .success(true)
                        .content(parsed.getContent())
                        .model(parsed.getModel())
                        .promptTokens(parsed.getUsage() != null ? parsed.getUsage().getPromptTokens() : 0)
                        .completionTokens(parsed.getUsage() != null ? parsed.getUsage().getCompletionTokens() : 0)
                        .build();
            }
        } catch (IOException e) {
            log.error("OpenAI call failed", e);
            return LlmResponse.failure("OpenAI IO error: " + e.getMessage());
        }
    }

    private List<OpenAiChatRequest.Message> buildMessages(LlmRequest request) {
        if (request.getMessages() != null && !request.getMessages().isEmpty()) {
            return request.getMessages().stream()
                    .map(m -> OpenAiChatRequest.Message.builder()
                            .role(m.getRole())
                            .content(m.getContent())
                            .build())
                    .collect(Collectors.toList());
        }
        var list = new java.util.ArrayList<OpenAiChatRequest.Message>();
        if (request.getSystemPrompt() != null) {
            list.add(OpenAiChatRequest.Message.builder().role("system").content(request.getSystemPrompt()).build());
        }
        if (request.getUserPrompt() != null) {
            list.add(OpenAiChatRequest.Message.builder().role("user").content(request.getUserPrompt()).build());
        }
        return list;
    }
}
