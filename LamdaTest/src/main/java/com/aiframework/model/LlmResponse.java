package com.aiframework.model;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class LlmResponse {

    private final String content;
    private final String model;
    private final int promptTokens;
    private final int completionTokens;
    private final boolean success;
    private final String errorMessage;

    public static LlmResponse failure(String errorMessage) {
        return LlmResponse.builder()
                .success(false)
                .errorMessage(errorMessage)
                .build();
    }
}
