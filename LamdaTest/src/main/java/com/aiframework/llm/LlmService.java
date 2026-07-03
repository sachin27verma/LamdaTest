package com.aiframework.llm;

import com.aiframework.model.LlmRequest;
import com.aiframework.model.LlmResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class LlmService {

    private final LlmProviderFactory providerFactory;

    public LlmResponse complete(String systemPrompt, String userPrompt) {
        LlmRequest request = LlmRequest.builder()
                .systemPrompt(systemPrompt)
                .userPrompt(userPrompt)
                .build();
        return complete(request);
    }

    public LlmResponse complete(LlmRequest request) {
        LlmProvider provider = providerFactory.getActiveProvider();
        log.debug("Dispatching LLM request to provider '{}'", provider.getProviderName());
        long start = System.currentTimeMillis();
        LlmResponse response = provider.complete(request);
        long elapsed = System.currentTimeMillis() - start;
        if (response.isSuccess()) {
            log.debug("LLM response received in {}ms — {} prompt tokens, {} completion tokens",
                    elapsed, response.getPromptTokens(), response.getCompletionTokens());
        } else {
            log.error("LLM call failed after {}ms: {}", elapsed, response.getErrorMessage());
        }
        return response;
    }
}
