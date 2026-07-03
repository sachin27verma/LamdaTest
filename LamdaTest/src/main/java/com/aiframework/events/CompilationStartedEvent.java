package com.aiframework.events;

import java.util.List;
import java.util.Map;

public class CompilationStartedEvent extends BaseFrameworkEvent {

    private final List<String> filesToCompile;

    public CompilationStartedEvent(Object source, String correlationId, String moduleName,
                                    String testName, List<String> filesToCompile,
                                    Map<String, Object> metadata) {
        super(source, correlationId, moduleName, testName, metadata);
        this.filesToCompile = filesToCompile;
    }

    public List<String> getFilesToCompile() { return filesToCompile; }
}
