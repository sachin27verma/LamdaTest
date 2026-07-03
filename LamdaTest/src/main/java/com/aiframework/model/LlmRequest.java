package com.aiframework.model;

import lombok.Builder;
import lombok.Getter;

import java.util.List;
import java.util.Map;

@Getter
@Builder
public class LlmRequest {

    private final String systemPrompt;
    private final String userPrompt;
    private final List<Message> messages;
    private final double temperature;
    @Builder.Default
    private final int maxTokens = 4096;
    private final Map<String, Object> metadata;

    @Getter
    @Builder
    public static class Message {
        private final String role;
        private final String content;
    }
}
