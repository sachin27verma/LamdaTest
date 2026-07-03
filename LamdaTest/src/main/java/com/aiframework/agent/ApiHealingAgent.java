package com.aiframework.agent;

import com.aiframework.events.ApiHealedEvent;
import com.aiframework.events.ApiHealingRequestedEvent;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ApiHealingAgent extends AbstractBaseAgent {

    private final ApplicationEventPublisher eventPublisher;
    private final MemoryQueryService memoryQueryService;
    private final JavaSourcePatcher sourcePatcher;

    @Value("${framework.source-dir:src/main/java}")
    private String sourceDir;

    @Async
    @EventListener
    public void onApiHealingRequested(ApiHealingRequestedEvent event) {
        log.info("[{}] ApiHealingAgent triggered — endpoint: '{}', client: '{}'",
                event.getCorrelationId(), event.getEndpoint(), event.getFeignClientClass());

        // Check memory first
        Optional<MemoryEntry> cached = memoryQueryService.findSchemaFix(event.getEndpoint());
        if (cached.isPresent()) {
            log.info("[{}] Memory HIT — reusing cached schema fix", event.getCorrelationId());
            applyMemoryFix(event, cached.get());
            return;
        }

        // Read current source files to give LLM context
        String feignClientCode = readSourceFile(event.getFeignClientClass());
        String dtoClass = (String) event.getMetadata().getOrDefault("dtoClass", "");
        String dtoCode = dtoClass.isBlank() ? "" : readSourceFile(dtoClass);
        String openApiSpec = (String) event.getMetadata().getOrDefault("openApiSpec", "");

        Map<String, String> variables = Map.of(
                "moduleName", orEmpty(event.getModuleName()),
                "testName", orEmpty(event.getTestName()),
                "feignClientClass", orEmpty(event.getFeignClientClass()),
                "endpoint", orEmpty(event.getEndpoint()),
                "errorMessage", orEmpty(event.getErrorMessage()),
                "responseBody", orEmpty(event.getResponseBody()),
                "dtoCode", orEmpty(dtoCode),
                "feignClientCode", orEmpty(feignClientCode),
                "openApiSpec", orEmpty(openApiSpec),
                "memoryContext", "No prior fixes found."
        );

        LlmResponse response = callLlm("api_healing", variables);
        if (!response.isSuccess()) {
            log.error("[{}] LLM call failed: {}", event.getCorrelationId(), response.getErrorMessage());
            return;
        }

        parseJson(response.getContent(), HealingResult.class).ifPresentOrElse(
                result -> {
                    log.info("[{}] API heal type: {} (confidence={})",
                            event.getCorrelationId(), result.getHealingType(), result.getConfidenceScore());

                    if (result.getConfidenceScore() < 0.65) {
                        log.warn("[{}] Confidence too low — skipping automatic patch", event.getCorrelationId());
                        return;
                    }

                    List<String> changedFiles = new ArrayList<>();
                    applyDtoFix(result, dtoClass, changedFiles);
                    applyFeignFix(result, event.getFeignClientClass(), changedFiles);

                    if (changedFiles.isEmpty()) {
                        log.warn("[{}] No files were patched", event.getCorrelationId());
                        return;
                    }

                    memoryQueryService.recordSchemaFix(
                            event.getModuleName(), event.getTestName(),
                            event.getEndpoint(), result.getRootCause(),
                            result.getConfidenceScore(), false);

                    eventPublisher.publishEvent(new ApiHealedEvent(
                            this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                            event.getFeignClientClass(), changedFiles, event.getMetadata()));
                },
                () -> log.error("[{}] Failed to parse LLM healing response", event.getCorrelationId())
        );
    }

    private void applyDtoFix(HealingResult result, String dtoClass, List<String> changedFiles) {
        if (result.getDtoChanges() == null || !result.getDtoChanges().isRequired()) return;
        if (dtoClass == null || dtoClass.isBlank()) return;
        String filePath = sourcePatcher.resolveClassToPath(sourceDir, dtoClass);
        boolean patched = sourcePatcher.patchSnippet(
                filePath,
                result.getDtoChanges().getOriginalCode(),
                result.getDtoChanges().getFixedCode());
        if (patched) changedFiles.add(filePath);
    }

    private void applyFeignFix(HealingResult result, String feignClientClass, List<String> changedFiles) {
        if (result.getFeignClientChanges() == null || !result.getFeignClientChanges().isRequired()) return;
        if (feignClientClass == null || feignClientClass.isBlank()) return;
        String filePath = sourcePatcher.resolveClassToPath(sourceDir, feignClientClass);
        boolean patched = sourcePatcher.patchSnippet(
                filePath,
                result.getFeignClientChanges().getOriginalCode(),
                result.getFeignClientChanges().getFixedCode());
        if (patched) changedFiles.add(filePath);
    }

    private void applyMemoryFix(ApiHealingRequestedEvent event, MemoryEntry cached) {
        log.info("[{}] Applying cached fix: '{}'", event.getCorrelationId(), cached.getHealedValue());
        eventPublisher.publishEvent(new ApiHealedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                event.getFeignClientClass(), List.of(), event.getMetadata()));
    }

    private String readSourceFile(String fqcn) {
        if (fqcn == null || fqcn.isBlank()) return "";
        String path = sourcePatcher.resolveClassToPath(sourceDir, fqcn);
        return sourcePatcher.readFile(path);
    }

    private String orEmpty(String s) { return s != null ? s : ""; }

    @Override
    protected AgentType getSupportedType() { return AgentType.API_HEALING; }

    @Override
    protected AgentResult doExecute(AgentContext context) {
        return AgentResult.failure("Use event-driven invocation via ApiHealingRequestedEvent");
    }

    @Override
    public String getName() { return "ApiHealingAgent"; }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class HealingResult {
        private String healingType;
        private String rootCause;
        private double confidenceScore;
        private CodeChange dtoChanges;
        private CodeChange feignClientChanges;
        private String explanation;

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        static class CodeChange {
            private boolean required;
            private String originalCode;
            private String fixedCode;
        }
    }
}
