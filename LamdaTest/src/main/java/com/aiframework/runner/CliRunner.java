package com.aiframework.runner;

import com.aiframework.agent.TestGenerationAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CliRunner implements CommandLineRunner {

    private final TestGenerationAgent testGenerationAgent;

    @Override
    public void run(String... args) throws Exception {
        if (args.length < 2) return;

        String command = args[0];
        String argument = args[1];

        switch (command) {
            case "generate-module" -> {
                File yamlFile = new File(argument);
                if (!yamlFile.exists()) {
                    // Also check in resources/modules/
                    yamlFile = new File("src/main/resources/modules/" + argument);
                }
                if (!yamlFile.exists()) {
                    log.error("Module YAML not found: {}", argument);
                    System.exit(1);
                }
                log.info("Generating module from: {}", yamlFile.getAbsolutePath());
                List<String> generated = testGenerationAgent.generateFromYaml(yamlFile);
                log.info("Generation complete — {} files created:", generated.size());
                generated.forEach(f -> System.out.println("  " + f));
            }
            default -> log.warn("Unknown command: '{}'. Available: generate-module <yaml-file>", command);
        }
    }
}
