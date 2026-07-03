package com.aiframework.agent;

import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;

public interface Agent {

    String getName();

    boolean canHandle(AgentContext context);

    AgentResult execute(AgentContext context);
}
