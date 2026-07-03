package com.aiframework.events;

import java.util.Map;

public class TestStartedEvent extends BaseFrameworkEvent {

    public TestStartedEvent(Object source, String correlationId, String moduleName,
                             String testName, Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
    }
}
