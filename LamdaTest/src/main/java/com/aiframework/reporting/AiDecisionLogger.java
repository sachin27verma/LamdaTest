package com.aiframework.reporting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
@RequiredArgsConstructor
public class AiDecisionLogger {

    private final ObjectMapper objectMapper;
    private final CopyOnWriteArrayList<ObjectNode> decisions = new CopyOnWriteArrayList<>();

    public void log(String decisionType, String input, String output, double confidence, String correlationId) {
        ObjectNode entry = objectMapper.createObjectNode()
                .put("timestamp", Instant.now().toString())
                .put("correlationId", correlationId)
                .put("decisionType", decisionType)
                .put("input", input)
                .put("output", output)
                .put("confidence", confidence);
        decisions.add(entry);
        log.info("[AI-DECISION] type={} correlationId={} confidence={}", decisionType, correlationId, confidence);
    }

    public void logLocatorHealing(String old, String newLoc, double confidence, String correlationId) {
        log("LOCATOR_HEALING", old, newLoc, confidence, correlationId);
    }

    public void logApiHealing(String endpoint, String description, double confidence, String correlationId) {
        log("API_HEALING", endpoint, description, confidence, correlationId);
    }

    public void logClassification(String failureMessage, String category, double confidence, String correlationId) {
        log("FAILURE_CLASSIFICATION", failureMessage, category, confidence, correlationId);
    }

    public void logRca(String summary, double confidence, String correlationId) {
        log("ROOT_CAUSE_ANALYSIS", "failure event", summary, confidence, correlationId);
    }

    public String exportJson() throws IOException {
        ArrayNode arr = objectMapper.createArrayNode();
        decisions.forEach(arr::add);
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(arr);
    }

    public void flushToFile(String targetDir) {
        try {
            Path dir = Paths.get(targetDir);
            Files.createDirectories(dir);
            Path file = dir.resolve("ai-decisions-" + System.currentTimeMillis() + ".json");
            Files.writeString(file, exportJson());
            log.info("AI decisions flushed to: {}", file);
        } catch (IOException e) {
            log.error("Failed to flush AI decisions", e);
        }
    }
}
