package com.aiframework.reporting;

import io.qameta.allure.Allure;
import io.qameta.allure.model.Status;
import io.qameta.allure.model.StepResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Slf4j
@Service
public class AllureReportService {

    public void attachText(String name, String content) {
        try (InputStream is = new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8))) {
            Allure.addAttachment(name, "text/plain", is, ".txt");
        } catch (IOException e) {
            log.warn("Failed to attach text to Allure: {}", name, e);
        }
    }

    public void attachJson(String name, String jsonContent) {
        try (InputStream is = new ByteArrayInputStream(jsonContent.getBytes(StandardCharsets.UTF_8))) {
            Allure.addAttachment(name, "application/json", is, ".json");
        } catch (IOException e) {
            log.warn("Failed to attach JSON to Allure: {}", name, e);
        }
    }

    public void attachScreenshot(String name, byte[] imageBytes) {
        try (InputStream is = new ByteArrayInputStream(imageBytes)) {
            Allure.addAttachment(name, "image/png", is, ".png");
        } catch (IOException e) {
            log.warn("Failed to attach screenshot to Allure: {}", name, e);
        }
    }

    public void attachScreenshotFromFile(String name, Path screenshotPath) {
        try {
            byte[] bytes = Files.readAllBytes(screenshotPath);
            attachScreenshot(name, bytes);
        } catch (IOException e) {
            log.warn("Failed to read screenshot file for Allure: {}", screenshotPath, e);
        }
    }

    public void addHealingStep(String oldLocator, String newLocator, double confidence) {
        String stepName = String.format("AI Self-Healing: locator updated (confidence: %.0f%%)", confidence * 100);
        StepResult step = new StepResult()
                .setName(stepName)
                .setStatus(Status.PASSED);
        Allure.getLifecycle().startStep(UUID.randomUUID().toString(), step);
        Allure.addAttachment("Healing Detail",
                String.format("Old: %s%nNew: %s%nConfidence: %.2f", oldLocator, newLocator, confidence));
        Allure.getLifecycle().stopStep();
    }

    public void addApiHealingStep(String endpoint, String description) {
        StepResult step = new StepResult()
                .setName("AI Self-Healing: API schema updated — " + endpoint)
                .setStatus(Status.PASSED);
        Allure.getLifecycle().startStep(UUID.randomUUID().toString(), step);
        Allure.addAttachment("API Healing Detail", description);
        Allure.getLifecycle().stopStep();
    }

    public void addLabel(String name, String value) {
        Allure.label(name, value);
    }

    public void addLink(String name, String url) {
        Allure.link(name, url);
    }
}
