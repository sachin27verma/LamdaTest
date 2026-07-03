package com.aiframework.llm;

import com.aiframework.model.LlmRequest;
import com.aiframework.model.LlmResponse;

public interface LlmProvider {

    String getProviderName();

    LlmResponse complete(LlmRequest request);

    boolean isAvailable();
}
