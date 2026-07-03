package com.aiframework.llm.gemini;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class GeminiRequest {

    private final List<Content> contents;
    @JsonProperty("generationConfig")
    private final GenerationConfig generationConfig;
    @JsonProperty("systemInstruction")
    private final SystemInstruction systemInstruction;

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Content {
        private final String role;
        private final List<Part> parts;
    }

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Part {
        private final String text;
    }

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GenerationConfig {
        private final double temperature;
        @JsonProperty("maxOutputTokens")
        private final int maxOutputTokens;
    }

    @Getter
    @Builder
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SystemInstruction {
        private final List<Part> parts;
    }
}
