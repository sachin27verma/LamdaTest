package com.aiframework.llm.claude;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class ClaudeRequest {

    private final String model;
    private final List<Message> messages;
    private final String system;
    @JsonProperty("max_tokens")
    private final int maxTokens;
    private final double temperature;

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Message {
        private final String role;
        private final String content;
    }
}
