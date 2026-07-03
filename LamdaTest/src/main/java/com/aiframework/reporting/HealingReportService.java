package com.aiframework.reporting;

import com.aiframework.events.HealingCompletedEvent;
import com.aiframework.events.LocatorHealedEvent;
import com.aiframework.events.ApiHealedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class HealingReportService {

    private final ObjectMapper objectMapper;
    private final AllureReportService allureReportService;

    private final CopyOnWriteArrayList<ObjectNode> healingEvents = new CopyOnWriteArrayList<>();
    private final AtomicInteger totalHealings = new AtomicInteger(0);
    private final AtomicInteger successfulHealings = new AtomicInteger(0);

    @EventListener
    @Async
    public void onLocatorHealed(LocatorHealedEvent event) {
        ObjectNode entry = objectMapper.createObjectNode()
                .put("timestamp", Instant.now().toString())
                .put("type", "LOCATOR")
                .put("module", event.getModuleName())
                .put("test", event.getTestName())
                .put("pageObjectClass", event.getPageObjectClass())
                .put("oldLocator", event.getOldLocator())
                .put("newLocator", event.getNewLocator())
                .put("updatedFile", event.getUpdatedFilePath());
        healingEvents.add(entry);
        totalHealings.incrementAndGet();
        successfulHealings.incrementAndGet();
        log.info("Healing recorded: LOCATOR for {}", event.getPageObjectClass());
    }

    @EventListener
    @Async
    public void onApiHealed(ApiHealedEvent event) {
        ObjectNode entry = objectMapper.createObjectNode()
                .put("timestamp", Instant.now().toString())
                .put("type", "API")
                .put("module", event.getModuleName())
                .put("test", event.getTestName())
                .put("feignClientClass", event.getFeignClientClass());
        ArrayNode files = entry.putArray("changedFiles");
        if (event.getChangedFiles() != null) {
            event.getChangedFiles().forEach(files::add);
        }
        healingEvents.add(entry);
        totalHealings.incrementAndGet();
        successfulHealings.incrementAndGet();
    }

    @EventListener
    @Async
    public void onHealingCompleted(HealingCompletedEvent event) {
        if (!event.isSuccess()) {
            totalHealings.incrementAndGet();
            log.warn("Healing failed for module: {}", event.getModuleName());
        }

        try {
            String json = generateHealingSummaryJson();
            allureReportService.attachJson("Healing Summary Report", json);
        } catch (Exception e) {
            log.error("Failed to attach healing summary to Allure", e);
        }

        String reportDir = "target/healing-reports";
        try {
            Path dir = Paths.get(reportDir);
            Files.createDirectories(dir);
            Path file = dir.resolve("healing-" + System.currentTimeMillis() + ".json");
            Files.writeString(file, generateHealingSummaryJson());
            log.info("Healing report saved to: {}", file);
        } catch (IOException e) {
            log.error("Failed to save healing report", e);
        }
    }

    private String generateHealingSummaryJson() throws IOException {
        ObjectNode summary = objectMapper.createObjectNode()
                .put("generatedAt", Instant.now().toString())
                .put("totalHealings", totalHealings.get())
                .put("successfulHealings", successfulHealings.get())
                .put("failedHealings", totalHealings.get() - successfulHealings.get());

        ArrayNode events = summary.putArray("events");
        healingEvents.forEach(events::add);

        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(summary);
    }
}
