package com.aiframework.agent;

import com.aiframework.events.FailureClassifiedEvent;
import com.aiframework.events.FailureDetectedEvent;
import com.aiframework.memory.MemoryQueryService;
import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.FailureClassification;
import com.aiframework.model.LlmResponse;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class FailureClassificationAgent extends AbstractBaseAgent {

    private final ApplicationEventPublisher eventPublisher;
    private final MemoryQueryService memoryQueryService;

    @Async
    @EventListener
    public void onFailureDetected(FailureDetectedEvent event) {
        log.info("[{}] FailureClassificationAgent triggered for test '{}'",
                event.getCorrelationId(), event.getTestName());

        Throwable cause = event.getCause();
        String stackTrace = cause != null ? stackTraceToString(cause) : "N/A";
        String errorMessage = cause != null ? cause.getMessage() : "Unknown error";

        Map<String, String> variables = Map.of(
                "moduleName", orEmpty(event.getModuleName()),
                "testName", orEmpty(event.getTestName()),
                "testType", orEmpty((String) event.getMetadata().get("testType")),
                "failureMessage", orEmpty(errorMessage),
                "stackTrace", stackTrace,
                "domSnapshot", orEmpty(event.getDomSnapshot()),
                "consoleLogs", orEmpty((String) event.getMetadata().get("consoleLogs")),
                "networkLogs", orEmpty((String) event.getMetadata().get("networkLogs"))
        );

        LlmResponse response = callLlm("failure_classification", variables);
        if (!response.isSuccess()) {
            log.error("[{}] LLM call failed during classification: {}", event.getCorrelationId(), response.getErrorMessage());
            publishUnknownClassification(event);
            return;
        }

        parseJson(response.getContent(), ClassificationResult.class).ifPresentOrElse(
                result -> {
                    FailureClassification classification = FailureClassification.builder()
                            .category(mapCategory(result.getCategory()))
                            .rootCause(result.getRootCause())
                            .confidenceScore(result.getConfidenceScore())
                            .suggestedAction(result.getSuggestedAction())
                            .healable(result.isHealable())
                            .build();

                    log.info("[{}] Classified as {} (confidence={})",
                            event.getCorrelationId(), classification.getCategory(), classification.getConfidenceScore());

                    eventPublisher.publishEvent(new FailureClassifiedEvent(
                            this, event.getCorrelationId(), event.getModuleName(),
                            event.getTestName(), classification, event.getMetadata()));
                },
                () -> publishUnknownClassification(event)
        );
    }

    private void publishUnknownClassification(FailureDetectedEvent event) {
        FailureClassification unknown = FailureClassification.builder()
                .category(FailureClassification.FailureCategory.UNKNOWN)
                .rootCause("Classification failed — manual review required")
                .confidenceScore(0.0)
                .suggestedAction("Review failure manually")
                .healable(false)
                .build();
        eventPublisher.publishEvent(new FailureClassifiedEvent(
                this, event.getCorrelationId(), event.getModuleName(),
                event.getTestName(), unknown, event.getMetadata()));
    }

    private FailureClassification.FailureCategory mapCategory(String raw) {
        if (raw == null) return FailureClassification.FailureCategory.UNKNOWN;
        try {
            return FailureClassification.FailureCategory.valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException e) {
            return FailureClassification.FailureCategory.UNKNOWN;
        }
    }

    private String stackTraceToString(Throwable t) {
        java.io.StringWriter sw = new java.io.StringWriter();
        t.printStackTrace(new java.io.PrintWriter(sw));
        String full = sw.toString();
        return full.length() > 3000 ? full.substring(0, 3000) + "\n...(truncated)" : full;
    }

    private String orEmpty(String s) {
        return s != null ? s : "";
    }

    @Override
    protected AgentType getSupportedType() {
        return AgentType.FAILURE_CLASSIFICATION;
    }

    @Override
    protected AgentResult doExecute(AgentContext context) {
        return AgentResult.failure("Use event-driven invocation via FailureDetectedEvent");
    }

    @Override
    public String getName() {
        return "FailureClassificationAgent";
    }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class ClassificationResult {
        private String category;
        private String rootCause;
        private double confidenceScore;
        private String suggestedAction;
        private boolean healable;
    }
}
