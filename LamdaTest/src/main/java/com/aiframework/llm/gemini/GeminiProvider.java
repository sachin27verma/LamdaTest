package com.aiframework.llm.gemini;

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
public class GeminiProvider implements LlmProvider {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final FrameworkProperties.LlmProperties.GeminiProperties props;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public GeminiProvider(FrameworkProperties frameworkProperties, ObjectMapper objectMapper) {
        this.props = frameworkProperties.getLlm().getGemini();
        this.objectMapper = objectMapper;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .readTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .writeTimeout(props.getTimeoutSeconds(), TimeUnit.SECONDS)
                .build();
    }

    @Override
    public String getProviderName() {
        return "gemini";
    }

    @Override
    public boolean isAvailable() {
        return props.getApiKey() != null && !props.getApiKey().isBlank();
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        try {
            List<GeminiRequest.Content> contents = buildContents(request);

            GeminiRequest.SystemInstruction systemInstruction = null;
            if (request.getSystemPrompt() != null && !request.getSystemPrompt().isBlank()) {
                systemInstruction = GeminiRequest.SystemInstruction.builder()
                        .parts(List.of(GeminiRequest.Part.builder().text(request.getSystemPrompt()).build()))
                        .build();
            }

            GeminiRequest geminiRequest = GeminiRequest.builder()
                    .contents(contents)
                    .systemInstruction(systemInstruction)
                    .generationConfig(GeminiRequest.GenerationConfig.builder()
                            .temperature(request.getTemperature() > 0 ? request.getTemperature() : props.getTemperature())
                            .maxOutputTokens(request.getMaxTokens() > 0 ? request.getMaxTokens() : props.getMaxTokens())
                            .build())
                    .build();

            String json = objectMapper.writeValueAsString(geminiRequest);
            String url = String.format("%s/v1beta/models/%s:generateContent?key=%s",
                    props.getBaseUrl(), props.getModel(), props.getApiKey());

            log.debug("Gemini request to model {}: {} chars", props.getModel(), json.length());

            Request httpRequest = new Request.Builder()
                    .url(url)
                    .header("Content-Type", "application/json")
                    .post(RequestBody.create(json, JSON))
                    .build();

            try (Response response = httpClient.newCall(httpRequest).execute()) {
                String body = response.body() != null ? response.body().string() : "";
                if (!response.isSuccessful()) {
                    log.error("Gemini HTTP {}: {}", response.code(), body);
                    return LlmResponse.failure("Gemini error " + response.code() + ": " + body);
                }
                GeminiResponse parsed = objectMapper.readValue(body, GeminiResponse.class);
                int promptTokens = parsed.getUsageMetadata() != null ? parsed.getUsageMetadata().getPromptTokenCount() : 0;
                int completionTokens = parsed.getUsageMetadata() != null ? parsed.getUsageMetadata().getCandidatesTokenCount() : 0;
                return LlmResponse.builder()
                        .success(true)
                        .content(parsed.getContent())
                        .model(props.getModel())
                        .promptTokens(promptTokens)
                        .completionTokens(completionTokens)
                        .build();
            }
        } catch (IOException e) {
            log.error("Gemini call failed", e);
            return LlmResponse.failure("Gemini IO error: " + e.getMessage());
        }
    }

    private List<GeminiRequest.Content> buildContents(LlmRequest request) {
        if (request.getMessages() != null && !request.getMessages().isEmpty()) {
            return request.getMessages().stream()
                    .filter(m -> !"system".equals(m.getRole()))
                    .map(m -> GeminiRequest.Content.builder()
                            .role("user".equals(m.getRole()) ? "user" : "model")
                            .parts(List.of(GeminiRequest.Part.builder().text(m.getContent()).build()))
                            .build())
                    .collect(Collectors.toList());
        }
        List<GeminiRequest.Content> contents = new ArrayList<>();
        if (request.getUserPrompt() != null) {
            contents.add(GeminiRequest.Content.builder()
                    .role("user")
                    .parts(List.of(GeminiRequest.Part.builder().text(request.getUserPrompt()).build()))
                    .build());
        }
        return contents;
    }
}
