package com.aiframework.events;

import java.util.Map;

public class FailureDetectedEvent extends BaseFrameworkEvent {

    private final Throwable cause;
    private final String failureType;
    private final String screenshotPath;
    private final String domSnapshot;

    public FailureDetectedEvent(Object source, String correlationId, String moduleName,
                                 String testName, Throwable cause, String failureType,
                                 String screenshotPath, String domSnapshot,
                                 Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.cause = cause;
        this.failureType = failureType;
        this.screenshotPath = screenshotPath;
        this.domSnapshot = domSnapshot;
    }

    public Throwable getCause() { return cause; }
    public String getFailureType() { return failureType; }
    public String getScreenshotPath() { return screenshotPath; }
    public String getDomSnapshot() { return domSnapshot; }
}
