package com.aiframework.agent;

import com.aiframework.events.LocatorHealedEvent;
import com.aiframework.events.LocatorHealingRequestedEvent;
import com.aiframework.memory.MemoryEntry;
import com.aiframework.memory.MemoryQueryService;
import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.LlmResponse;
import com.aiframework.utils.JavaSourcePatcher;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class LocatorHealingAgent extends AbstractBaseAgent {

    private final ApplicationEventPublisher eventPublisher;
    private final MemoryQueryService memoryQueryService;
    private final JavaSourcePatcher sourcePatcher;

    @Value("${framework.source-dir:src/main/java}")
    private String sourceDir;

    @Async
    @EventListener
    public void onLocatorHealingRequested(LocatorHealingRequestedEvent event) {
        log.info("[{}] LocatorHealingAgent triggered — locator: '{}'",
                event.getCorrelationId(), event.getFailedLocator());

        // 1. Check memory for a prior fix before calling LLM
        Optional<MemoryEntry> cached = memoryQueryService.findLocatorFix(event.getFailedLocator());
        if (cached.isPresent()) {
            log.info("[{}] Memory HIT — reusing cached locator fix", event.getCorrelationId());
            applyFix(event, event.getFailedLocator(), cached.get().getHealedValue(),
                    cached.get().getConfidenceScore(), true);
            return;
        }

        // 2. Call LLM
        Map<String, String> variables = Map.of(
                "moduleName", orEmpty(event.getModuleName()),
                "testName", orEmpty(event.getTestName()),
                "pageUrl", orEmpty((String) event.getMetadata().get("pageUrl")),
                "pageObjectClass", orEmpty(event.getPageObjectClass()),
                "failedLocator", orEmpty(event.getFailedLocator()),
                "previousDom", orEmpty((String) event.getMetadata().get("previousDom")),
                "currentDom", orEmpty(event.getDomSnapshot()),
                "screenshotPath", orEmpty(event.getScreenshotPath()),
                "memoryContext", "No prior fixes found."
        );

        LlmResponse response = callLlm("locator_healing", variables);
        if (!response.isSuccess()) {
            log.error("[{}] LLM call failed: {}", event.getCorrelationId(), response.getErrorMessage());
            return;
        }

        parseJson(response.getContent(), HealingResult.class).ifPresentOrElse(
                result -> {
                    log.info("[{}] LLM suggested locator: '{}' (confidence={})",
                            event.getCorrelationId(), result.getNewLocator(), result.getConfidenceScore());

                    if (result.getConfidenceScore() < 0.65) {
                        log.warn("[{}] Confidence {} below threshold — skipping automatic patch",
                                event.getCorrelationId(), result.getConfidenceScore());
                        return;
                    }

                    applyFix(event, event.getFailedLocator(), result.getNewLocator(),
                            result.getConfidenceScore(), false);
                },
                () -> log.error("[{}] Failed to parse LLM healing response", event.getCorrelationId())
        );
    }

    private void applyFix(LocatorHealingRequestedEvent event, String oldLocator,
                           String newLocator, double confidence, boolean fromMemory) {
        String filePath = resolvePageObjectPath(event.getPageObjectClass());
        boolean patched = sourcePatcher.patchLocator(filePath, oldLocator, newLocator);

        if (!patched) {
            log.error("[{}] Failed to patch locator in {}", event.getCorrelationId(), filePath);
            return;
        }

        if (!fromMemory) {
            memoryQueryService.recordLocatorFix(
                    event.getModuleName(), event.getTestName(),
                    oldLocator, newLocator, confidence, false);
        }

        eventPublisher.publishEvent(new LocatorHealedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                event.getPageObjectClass(), oldLocator, newLocator, filePath,
                event.getMetadata()));
    }

    private String resolvePageObjectPath(String pageObjectClass) {
        if (pageObjectClass == null) return "";
        return sourcePatcher.resolveClassToPath(sourceDir, pageObjectClass);
    }

    private String orEmpty(String s) { return s != null ? s : ""; }

    @Override
    protected AgentType getSupportedType() { return AgentType.LOCATOR_HEALING; }

    @Override
    protected AgentResult doExecute(AgentContext context) {
        return AgentResult.failure("Use event-driven invocation via LocatorHealingRequestedEvent");
    }

    @Override
    public String getName() { return "LocatorHealingAgent"; }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class HealingResult {
        private String newLocator;
        private String locatorType;
        private String explanation;
        private double confidenceScore;
        private List<String> alternativeLocators;
    }
}
