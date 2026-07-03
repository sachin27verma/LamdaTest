package com.aiframework.runner;

import com.aiframework.events.CompilationFailedEvent;
import com.aiframework.events.CompilationStartedEvent;
import com.aiframework.events.CompilationSucceededEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompilationService {

    private final ApplicationEventPublisher eventPublisher;

    @Async
    @EventListener
    public void onCompilationStarted(CompilationStartedEvent event) {
        log.info("[{}] CompilationService triggered — compiling {} file(s)",
                event.getCorrelationId(), event.getFilesToCompile().size());
        compile(event.getCorrelationId(), event.getModuleName(), event.getTestName(),
                event.getFilesToCompile(), event.getMetadata());
    }

    public boolean compile(String correlationId, String moduleName, String testName,
                            List<String> files, java.util.Map<String, Object> metadata) {
        try {
            List<String> cmd = new ArrayList<>(List.of("mvn", "-B", "compile", "-q"));
            log.info("[{}] Running: {}", correlationId, String.join(" ", cmd));

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            pb.directory(new java.io.File("."));
            Process process = pb.start();

            String output;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                output = reader.lines().collect(Collectors.joining("\n"));
            }

            int exitCode = process.waitFor();
            if (exitCode == 0) {
                log.info("[{}] Compilation succeeded", correlationId);
                eventPublisher.publishEvent(new CompilationSucceededEvent(
                        this, correlationId, moduleName, testName, metadata));
                return true;
            } else {
                log.error("[{}] Compilation failed (exit={}):\n{}", correlationId, exitCode, output);
                eventPublisher.publishEvent(new CompilationFailedEvent(
                        this, correlationId, moduleName, testName, output, metadata));
                return false;
            }
        } catch (Exception e) {
            log.error("[{}] Compilation error", correlationId, e);
            eventPublisher.publishEvent(new CompilationFailedEvent(
                    this, correlationId, moduleName, testName, e.getMessage(), metadata));
            return false;
        }
    }
}
