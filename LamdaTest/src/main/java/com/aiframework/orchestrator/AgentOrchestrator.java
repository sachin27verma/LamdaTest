package com.aiframework.orchestrator;

import com.aiframework.agent.Agent;
import com.aiframework.events.*;
import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.FailureClassification;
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
public class AgentOrchestrator {

    private final ApplicationEventPublisher eventPublisher;
    private final List<Agent> agents;

    @Async
    @EventListener
    public void onFailureDetected(FailureDetectedEvent event) {
        log.info("[{}] Failure detected in test '{}' — invoking classification",
                event.getCorrelationId(), event.getTestName());
        // Classification agent will publish FailureClassifiedEvent
    }

    @Async
    @EventListener
    public void onFailureClassified(FailureClassifiedEvent event) {
        FailureClassification classification = event.getClassification();
        log.info("[{}] Failure classified as {} with confidence {}",
                event.getCorrelationId(), classification.getCategory(), classification.getConfidenceScore());

        if (!classification.isHealable()) {
            log.warn("[{}] Failure is not healable — skipping self-healing", event.getCorrelationId());
            return;
        }

        switch (classification.getCategory()) {
            case LOCATOR -> eventPublisher.publishEvent(new LocatorHealingRequestedEvent(
                    this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                    (String) event.getMetadata().get("pageObjectClass"),
                    (String) event.getMetadata().get("failedLocator"),
                    (String) event.getMetadata().get("domSnapshot"),
                    (String) event.getMetadata().get("screenshotPath"),
                    event.getMetadata()));
            case SCHEMA, BACKEND -> eventPublisher.publishEvent(new ApiHealingRequestedEvent(
                    this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                    (String) event.getMetadata().get("feignClientClass"),
                    (String) event.getMetadata().get("endpoint"),
                    (String) event.getMetadata().get("responseBody"),
                    classification.getRootCause(),
                    event.getMetadata()));
            default -> log.warn("[{}] No healing strategy for category {}",
                    event.getCorrelationId(), classification.getCategory());
        }
    }

    @Async
    @EventListener
    public void onLocatorHealed(LocatorHealedEvent event) {
        log.info("[{}] Locator healed — triggering compilation", event.getCorrelationId());
        eventPublisher.publishEvent(new CompilationStartedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                List.of(event.getUpdatedFilePath()), event.getMetadata()));
    }

    @Async
    @EventListener
    public void onApiHealed(ApiHealedEvent event) {
        log.info("[{}] API healed — triggering compilation", event.getCorrelationId());
        eventPublisher.publishEvent(new CompilationStartedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                event.getChangedFiles(), event.getMetadata()));
    }

    @Async
    @EventListener
    public void onCompilationSucceeded(CompilationSucceededEvent event) {
        log.info("[{}] Compilation succeeded — requesting selective rerun", event.getCorrelationId());
        eventPublisher.publishEvent(new RerunRequestedEvent(
                this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                List.of(event.getTestName()), event.getMetadata()));
    }

    @Async
    @EventListener
    public void onRerunCompleted(RerunCompletedEvent event) {
        if (event.isAllPassed()) {
            log.info("[{}] All rerun tests passed — creating Git commit", event.getCorrelationId());
            eventPublisher.publishEvent(new GitCommitRequestedEvent(
                    this, event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                    "fix/ai-heal-" + event.getCorrelationId().substring(0, 8),
                    "chore(ai-heal): self-healed test " + event.getTestName(),
                    (List<String>) event.getMetadata().getOrDefault("changedFiles", List.of()),
                    event.getMetadata()));
        } else {
            log.warn("[{}] Rerun failed after healing — {} tests still failing",
                    event.getCorrelationId(), event.getFailed());
        }
    }

    @Async
    @EventListener
    public void onPullRequestRequested(PullRequestRequestedEvent event) {
        log.info("[{}] Pull request requested for branch '{}'",
                event.getCorrelationId(), event.getBranchName());
    }
}
