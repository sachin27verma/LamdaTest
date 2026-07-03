package com.aiframework.events;

import java.util.Map;

public class LocatorHealingRequestedEvent extends BaseFrameworkEvent {

    private final String pageObjectClass;
    private final String failedLocator;
    private final String domSnapshot;
    private final String screenshotPath;

    public LocatorHealingRequestedEvent(Object source, String correlationId, String moduleName,
                                         String testName, String pageObjectClass, String failedLocator,
                                         String domSnapshot, String screenshotPath,
                                         Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.pageObjectClass = pageObjectClass;
        this.failedLocator = failedLocator;
        this.domSnapshot = domSnapshot;
        this.screenshotPath = screenshotPath;
    }

    public String getPageObjectClass() { return pageObjectClass; }
    public String getFailedLocator() { return failedLocator; }
    public String getDomSnapshot() { return domSnapshot; }
    public String getScreenshotPath() { return screenshotPath; }
}
