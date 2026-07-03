package com.aiframework.runner;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Component
public class ImpactAnalyser {

    @Value("${framework.test-source-dir:src/test/java}")
    private String testSourceDir;

    public List<String> findImpactedTests(String moduleName, List<String> changedFiles) {
        List<String> impacted = new ArrayList<>();

        if (changedFiles == null || changedFiles.isEmpty()) {
            return impacted;
        }

        // Derive class name hints from changed file paths
        List<String> changedClassHints = changedFiles.stream()
                .map(f -> new File(f).getName().replace(".java", ""))
                .collect(Collectors.toList());

        try (Stream<Path> paths = Files.walk(Path.of(testSourceDir))) {
            paths.filter(p -> p.toString().endsWith("Test.java") || p.toString().endsWith("Tests.java"))
                    .forEach(testFile -> {
                        try {
                            String content = Files.readString(testFile);
                            boolean impactsThis = changedClassHints.stream()
                                    .anyMatch(hint -> content.contains(hint));
                            boolean sameModule = moduleName == null ||
                                    content.toLowerCase().contains(moduleName.toLowerCase());
                            if (impactsThis || sameModule) {
                                String fqcn = pathToFqcn(testFile);
                                if (fqcn != null) {
                                    impacted.add(fqcn);
                                    log.debug("Impacted test detected: {}", fqcn);
                                }
                            }
                        } catch (IOException e) {
                            log.warn("Could not read test file: {}", testFile);
                        }
                    });
        } catch (IOException e) {
            log.warn("Could not scan test source directory: {}", testSourceDir);
        }

        log.info("Impact analysis found {} impacted tests for module '{}'", impacted.size(), moduleName);
        return impacted;
    }

    private String pathToFqcn(Path testFile) {
        String path = testFile.toString();
        String marker = testSourceDir.replace("/", File.separator);
        int idx = path.indexOf(marker);
        if (idx < 0) return null;
        String relative = path.substring(idx + marker.length() + 1);
        return relative.replace(File.separatorChar, '.').replace(".java", "");
    }
}
