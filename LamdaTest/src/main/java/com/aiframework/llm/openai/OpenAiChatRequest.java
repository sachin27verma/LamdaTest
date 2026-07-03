package com.aiframework.llm.openai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class OpenAiChatRequest {

    private final String model;
    private final List<Message> messages;
    private final double temperature;
    @JsonProperty("max_tokens")
    private final int maxTokens;

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Message {
        private final String role;
        private final String content;
    }
}
