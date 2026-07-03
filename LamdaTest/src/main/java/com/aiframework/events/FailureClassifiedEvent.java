package com.aiframework.events;

import com.aiframework.model.FailureClassification;

import java.util.Map;

public class FailureClassifiedEvent extends BaseFrameworkEvent {

    private final FailureClassification classification;

    public FailureClassifiedEvent(Object source, String correlationId, String moduleName,
                                   String testName, FailureClassification classification,
                                   Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.classification = classification;
    }

    public FailureClassification getClassification() { return classification; }
}
