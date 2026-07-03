package com.aiframework.events;

import java.util.Map;

public class UITestStartedEvent extends BaseFrameworkEvent {

    private final String pageUrl;

    public UITestStartedEvent(Object source, String correlationId, String moduleName,
                               String testName, String pageUrl, Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.pageUrl = pageUrl;
    }

    public String getPageUrl() {
        return pageUrl;
    }
}
