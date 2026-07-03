package com.aiframework.events;

import java.util.Map;

public class APITestStartedEvent extends BaseFrameworkEvent {

    private final String endpoint;
    private final String httpMethod;

    public APITestStartedEvent(Object source, String correlationId, String moduleName,
                                String testName, String endpoint, String httpMethod,
                                Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.endpoint = endpoint;
        this.httpMethod = httpMethod;
    }

    public String getEndpoint() { return endpoint; }
    public String getHttpMethod() { return httpMethod; }
}
