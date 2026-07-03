package com.aiframework.model;

import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

@Getter
@Builder
public class HealingRecord {

    private final String id;
    private final String moduleName;
    private final String testName;
    private final String healingType;
    private final String originalValue;
    private final String healedValue;
    private final double confidenceScore;
    private final boolean validated;
    private final Instant createdAt;
}
