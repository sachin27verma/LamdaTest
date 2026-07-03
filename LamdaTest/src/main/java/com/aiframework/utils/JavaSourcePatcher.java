package com.aiframework.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class JavaSourcePatcher {

    public boolean patchLocator(String filePath, String oldLocator, String newLocator) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                log.error("Source file not found: {}", filePath);
                return false;
            }
            String content = FileUtils.readFileToString(file, StandardCharsets.UTF_8);
            if (!content.contains(oldLocator)) {
                log.warn("Old locator '{}' not found in {}", oldLocator, filePath);
                return false;
            }
            String patched = content.replace(oldLocator, newLocator);
            FileUtils.writeStringToFile(file, patched, StandardCharsets.UTF_8);
            log.info("Patched locator in {}: '{}' → '{}'", filePath, oldLocator, newLocator);
            return true;
        } catch (IOException e) {
            log.error("Failed to patch locator in {}", filePath, e);
            return false;
        }
    }

    public boolean patchSnippet(String filePath, String originalSnippet, String fixedSnippet) {
        try {
            File file = new File(filePath);
            if (!file.exists()) {
                log.error("Source file not found: {}", filePath);
                return false;
            }
            String content = FileUtils.readFileToString(file, StandardCharsets.UTF_8);
            if (!content.contains(originalSnippet)) {
                log.warn("Original snippet not found in {} — attempting regex patch", filePath);
                return false;
            }
            String patched = content.replace(originalSnippet, fixedSnippet);
            FileUtils.writeStringToFile(file, patched, StandardCharsets.UTF_8);
            log.info("Patched snippet in {}", filePath);
            return true;
        } catch (IOException e) {
            log.error("Failed to patch snippet in {}", filePath, e);
            return false;
        }
    }

    public boolean writeFile(String filePath, String content) {
        try {
            Path path = Path.of(filePath);
            Files.createDirectories(path.getParent());
            Files.writeString(path, content, StandardCharsets.UTF_8);
            log.info("Wrote file: {}", filePath);
            return true;
        } catch (IOException e) {
            log.error("Failed to write file {}", filePath, e);
            return false;
        }
    }

    public String readFile(String filePath) {
        try {
            File file = new File(filePath);
            if (!file.exists()) return "";
            return FileUtils.readFileToString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Failed to read file {}", filePath, e);
            return "";
        }
    }

    public String resolveClassToPath(String baseSourceDir, String fullyQualifiedClassName) {
        String relativePath = fullyQualifiedClassName.replace('.', File.separatorChar) + ".java";
        return baseSourceDir + File.separator + relativePath;
    }
}
