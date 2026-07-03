package com.aiframework.memory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemoryQueryService {

    private static final int DEFAULT_SIMILAR_LIMIT = 3;

    private final MemoryStore memoryStore;

    public Optional<MemoryEntry> findLocatorFix(String failedLocator) {
        List<MemoryEntry> similar = memoryStore.findSimilar(
                failedLocator, MemoryEntry.MemoryType.LOCATOR_FIX, DEFAULT_SIMILAR_LIMIT);
        Optional<MemoryEntry> best = similar.stream()
                .filter(MemoryEntry::isValidated)
                .findFirst();
        best.ifPresent(e -> {
            memoryStore.incrementUseCount(e.getId());
            log.info("Memory HIT: reusing locator fix '{}' → '{}' (confidence={}, uses={})",
                    e.getOriginalValue(), e.getHealedValue(), e.getConfidenceScore(), e.getUseCount());
        });
        return best;
    }

    public Optional<MemoryEntry> findSchemaFix(String fieldOrEndpoint) {
        List<MemoryEntry> similar = memoryStore.findSimilar(
                fieldOrEndpoint, MemoryEntry.MemoryType.SCHEMA_FIX, DEFAULT_SIMILAR_LIMIT);
        Optional<MemoryEntry> best = similar.stream().filter(MemoryEntry::isValidated).findFirst();
        best.ifPresent(e -> memoryStore.incrementUseCount(e.getId()));
        return best;
    }

    public boolean isFlakyTest(String testName) {
        return memoryStore.findFlakyTests().stream()
                .anyMatch(e -> testName.equalsIgnoreCase(e.getTestName()));
    }

    public void recordLocatorFix(String moduleName, String testName, String failedLocator,
                                  String healedLocator, double confidence, boolean validated) {
        MemoryEntry entry = MemoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .type(MemoryEntry.MemoryType.LOCATOR_FIX)
                .moduleName(moduleName)
                .testName(testName)
                .key(failedLocator)
                .originalValue(failedLocator)
                .healedValue(healedLocator)
                .confidenceScore(confidence)
                .validated(validated)
                .useCount(0)
                .createdAt(Instant.now())
                .build();
        memoryStore.save(entry);
        log.info("Recorded locator fix in memory: '{}' → '{}'", failedLocator, healedLocator);
    }

    public void recordSchemaFix(String moduleName, String testName, String originalField,
                                 String fixedField, double confidence, boolean validated) {
        MemoryEntry entry = MemoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .type(MemoryEntry.MemoryType.SCHEMA_FIX)
                .moduleName(moduleName)
                .testName(testName)
                .key(originalField)
                .originalValue(originalField)
                .healedValue(fixedField)
                .confidenceScore(confidence)
                .validated(validated)
                .useCount(0)
                .createdAt(Instant.now())
                .build();
        memoryStore.save(entry);
        log.info("Recorded schema fix in memory: '{}' → '{}'", originalField, fixedField);
    }

    public void recordFlakyTest(String moduleName, String testName, String failurePattern) {
        MemoryEntry entry = MemoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .type(MemoryEntry.MemoryType.FLAKY_TEST)
                .moduleName(moduleName)
                .testName(testName)
                .key(testName)
                .originalValue(failurePattern)
                .confidenceScore(0.5)
                .validated(false)
                .useCount(0)
                .createdAt(Instant.now())
                .build();
        memoryStore.save(entry);
        log.info("Recorded flaky test in memory: {}", testName);
    }

    public void recordRca(String moduleName, String testName, String rcaSummary, double confidence) {
        MemoryEntry entry = MemoryEntry.builder()
                .id(UUID.randomUUID().toString())
                .type(MemoryEntry.MemoryType.RCA)
                .moduleName(moduleName)
                .testName(testName)
                .key(testName + ":rca")
                .originalValue(rcaSummary)
                .confidenceScore(confidence)
                .validated(false)
                .useCount(0)
                .createdAt(Instant.now())
                .build();
        memoryStore.save(entry);
    }
}
