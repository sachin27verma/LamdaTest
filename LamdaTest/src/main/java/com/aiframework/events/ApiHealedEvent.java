package com.aiframework.events;

import java.util.List;
import java.util.Map;

public class ApiHealedEvent extends BaseFrameworkEvent {

    private final String feignClientClass;
    private final List<String> changedFiles;

    public ApiHealedEvent(Object source, String correlationId, String moduleName,
                           String testName, String feignClientClass, List<String> changedFiles,
                           Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.feignClientClass = feignClientClass;
        this.changedFiles = changedFiles;
    }

    public String getFeignClientClass() { return feignClientClass; }
    public List<String> getChangedFiles() { return changedFiles; }
}
