package com.aiframework.model;

import lombok.Builder;
import lombok.Getter;

import java.util.Map;

@Getter
@Builder
public class AgentResult {

    private final boolean success;
    private final String message;
    private final double confidenceScore;
    private final Map<String, Object> data;

    public static AgentResult success(String message, Map<String, Object> data) {
        return AgentResult.builder()
                .success(true)
                .message(message)
                .confidenceScore(1.0)
                .data(data)
                .build();
    }

    public static AgentResult failure(String message) {
        return AgentResult.builder()
                .success(false)
                .message(message)
                .confidenceScore(0.0)
                .build();
    }
}
