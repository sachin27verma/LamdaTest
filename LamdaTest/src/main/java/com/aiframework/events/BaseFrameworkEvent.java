package com.aiframework.events;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Getter
public abstract class BaseFrameworkEvent extends ApplicationEvent {

    private final String correlationId;
    private final Instant occurredAt;
    private final String moduleName;
    private final String testName;
    private final Map<String, Object> metadata;

    protected BaseFrameworkEvent(Object source, String correlationId, String moduleName,
                                  String testName, Map<String, Object> metadata) {
        super(source);
        this.correlationId = correlationId != null ? correlationId : UUID.randomUUID().toString();
        this.occurredAt = Instant.now();
        this.moduleName = moduleName;
        this.testName = testName;
        this.metadata = metadata != null ? metadata : Map.of();
    }
}
