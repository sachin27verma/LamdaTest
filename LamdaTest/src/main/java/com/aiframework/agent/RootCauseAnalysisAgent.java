package com.aiframework.agent;

import com.aiframework.events.HealingCompletedEvent;
import com.aiframework.events.PullRequestRequestedEvent;
import com.aiframework.events.RerunCompletedEvent;
import com.aiframework.memory.MemoryQueryService;
import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.LlmResponse;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class RootCauseAnalysisAgent extends AbstractBaseAgent {

    private final ApplicationEventPublisher eventPublisher;
    private final MemoryQueryService memoryQueryService;

    @Async
    @EventListener
    public void onRerunCompleted(RerunCompletedEvent event) {
        if (!event.isAllPassed()) return;

        log.info("[{}] RootCauseAnalysisAgent generating report for '{}'",
                event.getCorrelationId(), event.getTestName());

        Map<String, String> variables = Map.of(
                "moduleName", orEmpty(event.getModuleName()),
                "testName", orEmpty(event.getTestName()),
                "failureCategory", orEmpty((String) event.getMetadata().get("failureCategory")),
                "appliedFix", orEmpty((String) event.getMetadata().get("appliedFix")),
                "fixValidated", "true",
                "failureDetails", orEmpty((String) event.getMetadata().get("failureDetails")),
                "changesDescription", orEmpty((String) event.getMetadata().get("changesDescription")),
                "rerunResults", String.format("passed=%d failed=%d total=%d",
                        event.getPassed(), event.getFailed(), event.getTotalRerun())
        );

        LlmResponse response = callLlm("root_cause_analysis", variables);
        if (!response.isSuccess()) {
            log.error("[{}] RCA LLM call failed: {}", event.getCorrelationId(), response.getErrorMessage());
            publishPrRequest(event, "AI-healed: " + event.getTestName(),
                    "Automated self-healing applied.", "N/A");
            return;
        }

        parseJson(response.getContent(), RcaResult.class).ifPresentOrElse(
                rca -> {
                    memoryQueryService.recordRca(event.getModuleName(), event.getTestName(),
                            rca.getWhyItFailed(), rca.getConfidenceScore());

                    @SuppressWarnings("unchecked")
                    List<String> changedFiles = (List<String>) event.getMetadata()
                            .getOrDefault("changedFiles", List.of());

                    eventPublisher.publishEvent(new HealingCompletedEvent(
                            this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                            true, orEmpty((String) event.getMetadata().get("healingType")),
                            changedFiles, null, event.getMetadata()));

                    publishPrRequest(event, rca.getPrTitle(), rca.getPrDescription(), rca.getWhyItFailed());
                },
                () -> publishPrRequest(event, "AI-healed: " + event.getTestName(),
                        "Automated self-healing applied.", "N/A")
        );
    }

    private void publishPrRequest(RerunCompletedEvent event, String prTitle,
                                   String prDesc, String rootCause) {
        String branchName = (String) event.getMetadata().getOrDefault(
                "branchName", "fix/ai-heal-" + event.getCorrelationId().substring(0, 8));
        @SuppressWarnings("unchecked")
        List<String> changedFiles = (List<String>) event.getMetadata().getOrDefault("changedFiles", List.of());
        String fixSummary = changedFiles.isEmpty() ? "No files changed" :
                "Changed: " + String.join(", ", changedFiles);

        eventPublisher.publishEvent(new PullRequestRequestedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                branchName, prTitle, prDesc, rootCause, fixSummary, event.getMetadata()));
    }

    private String orEmpty(String s) { return s != null ? s : ""; }

    @Override
    protected AgentType getSupportedType() { return AgentType.ROOT_CAUSE_ANALYSIS; }

    @Override
    protected AgentResult doExecute(AgentContext context) {
        return AgentResult.failure("Use event-driven invocation via RerunCompletedEvent");
    }

    @Override
    public String getName() { return "RootCauseAnalysisAgent"; }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class RcaResult {
        private String whyItFailed;
        private String whyFixIsCorrect;
        private List<String> potentialSideEffects;
        private double confidenceScore;
        private String confidenceReasoning;
        private List<String> recommendations;
        private String prTitle;
        private String prDescription;
    }
}
