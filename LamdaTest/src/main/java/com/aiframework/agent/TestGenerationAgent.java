package com.aiframework.agent;

import com.aiframework.model.AgentContext;
import com.aiframework.model.AgentResult;
import com.aiframework.model.LlmResponse;
import com.aiframework.model.ModuleDefinition;
import com.aiframework.utils.JavaSourcePatcher;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class TestGenerationAgent extends AbstractBaseAgent {

    private final JavaSourcePatcher sourcePatcher;

    @Value("${framework.base-package:com.aiframework}")
    private String basePackage;

    @Value("${framework.source-dir:src/main/java}")
    private String sourceDir;

    @Value("${framework.test-source-dir:src/test/java}")
    private String testSourceDir;

    public List<String> generateFromYaml(File yamlFile) throws Exception {
        ObjectMapper yamlMapper = new ObjectMapper(new YAMLFactory());
        ModuleDefinition module = yamlMapper.readValue(yamlFile, ModuleDefinition.class);
        return generateFromModule(module);
    }

    public List<String> generateFromModule(ModuleDefinition module) {
        log.info("TestGenerationAgent generating artifacts for module: {}", module.getModule());
        List<String> generatedFiles = new ArrayList<>();

        // Generate Page Object
        if (module.getFrontend() != null) {
            generatedFiles.addAll(generateUiArtifacts(module));
        }

        // Generate Feign Client + DTO + API Test
        if (module.getBackend() != null) {
            generatedFiles.addAll(generateApiArtifacts(module));
        }

        log.info("Generated {} files for module '{}'", generatedFiles.size(), module.getModule());
        return generatedFiles;
    }

    private List<String> generateUiArtifacts(ModuleDefinition module) {
        String moduleDef = describeModule(module);
        Map<String, String> vars = Map.of(
                "moduleDefinition", moduleDef,
                "basePackage", basePackage,
                "generationTask", "Generate a Playwright Java Page Object class and a TestNG UI test class for the module above. Include positive, negative, and boundary tests."
        );

        LlmResponse response = callLlm("test_generation", vars);
        if (!response.isSuccess()) {
            log.error("LLM call failed for UI generation: {}", response.getErrorMessage());
            return List.of();
        }

        return parseAndWriteFiles(response.getContent());
    }

    private List<String> generateApiArtifacts(ModuleDefinition module) {
        String moduleDef = describeModule(module);
        Map<String, String> vars = Map.of(
                "moduleDefinition", moduleDef,
                "basePackage", basePackage,
                "generationTask", "Generate a Feign Client interface, a DTO class, an API service, and a TestNG API test class for the module above. Include positive, negative, boundary, and authentication tests."
        );

        LlmResponse response = callLlm("test_generation", vars);
        if (!response.isSuccess()) {
            log.error("LLM call failed for API generation: {}", response.getErrorMessage());
            return List.of();
        }

        return parseAndWriteFiles(response.getContent());
    }

    private List<String> parseAndWriteFiles(String llmContent) {
        List<String> written = new ArrayList<>();
        parseJson(llmContent, GenerationResult.class).ifPresent(result -> {
            if (result.getFiles() == null) return;
            for (GenerationResult.GeneratedFile gf : result.getFiles()) {
                if (gf.getFilePath() == null || gf.getContent() == null) continue;
                boolean ok = sourcePatcher.writeFile(gf.getFilePath(), gf.getContent());
                if (ok) {
                    written.add(gf.getFilePath());
                    log.info("Generated: {}", gf.getFilePath());
                }
            }
        });
        return written;
    }

    private String describeModule(ModuleDefinition m) {
        StringBuilder sb = new StringBuilder();
        sb.append("module: ").append(m.getModule()).append("\n");
        if (m.getFrontend() != null) {
            sb.append("frontend:\n  page: ").append(m.getFrontend().getPage()).append("\n");
            if (m.getFrontend().getFields() != null) {
                sb.append("  fields: ").append(m.getFrontend().getFields()).append("\n");
            }
        }
        if (m.getBackend() != null) {
            sb.append("backend:\n  endpoint: ").append(m.getBackend().getEndpoint()).append("\n");
            sb.append("  method: ").append(m.getBackend().getMethod()).append("\n");
            if (m.getBackend().getPayload() != null) {
                sb.append("  payload: ").append(m.getBackend().getPayload()).append("\n");
            }
            if (m.getBackend().getResponseFields() != null) {
                sb.append("  responseFields: ").append(m.getBackend().getResponseFields()).append("\n");
            }
        }
        return sb.toString();
    }

    @Override
    protected AgentType getSupportedType() { return AgentType.TEST_GENERATION; }

    @Override
    protected AgentResult doExecute(AgentContext context) {
        return AgentResult.builder()
                .success(true)
                .message("TestGenerationAgent invoked programmatically via generateFromYaml()")
                .build();
    }

    @Override
    public String getName() { return "TestGenerationAgent"; }

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class GenerationResult {
        private List<GeneratedFile> files;
        private String summary;

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        static class GeneratedFile {
            private String filePath;
            private String content;
        }
    }
}
