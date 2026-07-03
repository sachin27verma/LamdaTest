package com.aiframework.events;

import java.util.Map;

public class RerunCompletedEvent extends BaseFrameworkEvent {

    private final boolean allPassed;
    private final int totalRerun;
    private final int passed;
    private final int failed;

    public RerunCompletedEvent(Object source, String correlationId, String moduleName,
                                String testName, boolean allPassed, int totalRerun,
                                int passed, int failed, Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.allPassed = allPassed;
        this.totalRerun = totalRerun;
        this.passed = passed;
        this.failed = failed;
    }

    public boolean isAllPassed() { return allPassed; }
    public int getTotalRerun() { return totalRerun; }
    public int getPassed() { return passed; }
    public int getFailed() { return failed; }
}
