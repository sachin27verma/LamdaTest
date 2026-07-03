package com.aiframework.events;

import java.util.Map;

public class LocatorHealedEvent extends BaseFrameworkEvent {

    private final String pageObjectClass;
    private final String oldLocator;
    private final String newLocator;
    private final String updatedFilePath;

    public LocatorHealedEvent(Object source, String correlationId, String moduleName,
                               String testName, String pageObjectClass, String oldLocator,
                               String newLocator, String updatedFilePath,
                               Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.pageObjectClass = pageObjectClass;
        this.oldLocator = oldLocator;
        this.newLocator = newLocator;
        this.updatedFilePath = updatedFilePath;
    }

    public String getPageObjectClass() { return pageObjectClass; }
    public String getOldLocator() { return oldLocator; }
    public String getNewLocator() { return newLocator; }
    public String getUpdatedFilePath() { return updatedFilePath; }
}
