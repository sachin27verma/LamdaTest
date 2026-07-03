package com.aiframework.memory;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class MemoryEntry {

    private String id;
    private MemoryType type;
    private String moduleName;
    private String testName;
    private String key;
    private String originalValue;
    private String healedValue;
    private double confidenceScore;
    private boolean validated;
    private int useCount;
    private Instant createdAt;
    private Instant lastUsedAt;
    private Map<String, String> tags;

    public enum MemoryType {
        LOCATOR_FIX,
        SCHEMA_FIX,
        ENDPOINT_FIX,
        FLAKY_TEST,
        FAILURE_PATTERN,
        RCA
    }
}
