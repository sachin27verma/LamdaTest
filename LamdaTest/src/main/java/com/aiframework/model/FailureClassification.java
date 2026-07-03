package com.aiframework.model;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class FailureClassification {

    private final FailureCategory category;
    private final String rootCause;
    private final double confidenceScore;
    private final String suggestedAction;
    private final boolean healable;

    public enum FailureCategory {
        LOCATOR,
        TIMING,
        BACKEND,
        AUTHENTICATION,
        ASSERTION,
        COMPILATION,
        SCHEMA,
        NETWORK,
        ENVIRONMENT,
        FLAKY,
        DEPENDENCY,
        UNKNOWN
    }
}
