package com.aiframework.events;

import java.util.Map;

public class ApiHealingRequestedEvent extends BaseFrameworkEvent {

    private final String feignClientClass;
    private final String endpoint;
    private final String responseBody;
    private final String errorMessage;

    public ApiHealingRequestedEvent(Object source, String correlationId, String moduleName,
                                     String testName, String feignClientClass, String endpoint,
                                     String responseBody, String errorMessage,
                                     Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.feignClientClass = feignClientClass;
        this.endpoint = endpoint;
        this.responseBody = responseBody;
        this.errorMessage = errorMessage;
    }

    public String getFeignClientClass() { return feignClientClass; }
    public String getEndpoint() { return endpoint; }
    public String getResponseBody() { return responseBody; }
    public String getErrorMessage() { return errorMessage; }
}
