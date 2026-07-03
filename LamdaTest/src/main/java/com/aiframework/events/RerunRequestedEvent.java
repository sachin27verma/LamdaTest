package com.aiframework.events;

import java.util.List;
import java.util.Map;

public class RerunRequestedEvent extends BaseFrameworkEvent {

    private final List<String> impactedTests;

    public RerunRequestedEvent(Object source, String correlationId, String moduleName,
                                String testName, List<String> impactedTests,
                                Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.impactedTests = impactedTests;
    }

    public List<String> getImpactedTests() { return impactedTests; }
}
