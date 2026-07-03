package com.aiframework.model;

import com.aiframework.agent.AgentType;
import lombok.Builder;
import lombok.Getter;

import java.util.Map;
import java.util.UUID;

@Getter
@Builder
public class AgentContext {

    @Builder.Default
    private final String correlationId = UUID.randomUUID().toString();

    private final AgentType agentType;
    private final String moduleName;
    private final String testName;
    private final Map<String, Object> metadata;
}
