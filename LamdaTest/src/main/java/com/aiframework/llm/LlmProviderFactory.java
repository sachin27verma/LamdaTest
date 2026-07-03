package com.aiframework.llm;

import com.aiframework.config.FrameworkProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
public class LlmProviderFactory {

    private final Map<String, LlmProvider> providers;
    private final String configuredProvider;

    public LlmProviderFactory(List<LlmProvider> providerList, FrameworkProperties props) {
        this.providers = providerList.stream()
                .collect(Collectors.toMap(LlmProvider::getProviderName, Function.identity()));
        this.configuredProvider = props.getLlm().getProvider();
        log.info("LLM providers registered: {} | active: {}", providers.keySet(), configuredProvider);
    }

    public LlmProvider getActiveProvider() {
        LlmProvider provider = providers.get(configuredProvider);
        if (provider == null) {
            throw new IllegalStateException("No LLM provider registered for name: " + configuredProvider);
        }
        if (!provider.isAvailable()) {
            log.warn("Provider '{}' has no API key configured — calls will fail", configuredProvider);
        }
        return provider;
    }

    public LlmProvider getProvider(String name) {
        LlmProvider provider = providers.get(name);
        if (provider == null) {
            throw new IllegalArgumentException("Unknown LLM provider: " + name);
        }
        return provider;
    }
}
