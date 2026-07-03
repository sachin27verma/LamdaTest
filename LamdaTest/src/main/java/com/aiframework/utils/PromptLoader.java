package com.aiframework.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class PromptLoader {

    private final Map<String, String> templateCache = new ConcurrentHashMap<>();

    public String load(String promptName) {
        return templateCache.computeIfAbsent(promptName, this::readFromClasspath);
    }

    public String load(String promptName, Map<String, String> variables) {
        String template = load(promptName);
        return substitute(template, variables);
    }

    private String readFromClasspath(String promptName) {
        String path = "prompts/" + promptName + ".txt";
        try {
            ClassPathResource resource = new ClassPathResource(path);
            try (InputStream is = resource.getInputStream()) {
                return IOUtils.toString(is, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            log.error("Prompt template not found: {}", path);
            throw new IllegalArgumentException("Prompt template not found: " + path, e);
        }
    }

    private String substitute(String template, Map<String, String> variables) {
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue() != null ? entry.getValue() : "");
        }
        return result;
    }
}
