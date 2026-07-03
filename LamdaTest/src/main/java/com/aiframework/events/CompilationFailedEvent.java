package com.aiframework.events;

import java.util.Map;

public class CompilationFailedEvent extends BaseFrameworkEvent {

    private final String compilerOutput;

    public CompilationFailedEvent(Object source, String correlationId, String moduleName,
                                   String testName, String compilerOutput,
                                   Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.compilerOutput = compilerOutput;
    }

    public String getCompilerOutput() { return compilerOutput; }
}
