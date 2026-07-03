package com.aiframework.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "framework")
public class FrameworkProperties {

    private LlmProperties llm = new LlmProperties();
    private PlaywrightProperties playwright = new PlaywrightProperties();
    private GitProperties git = new GitProperties();
    private GithubProperties github = new GithubProperties();
    private HealingProperties healing = new HealingProperties();
    private ReportingProperties reporting = new ReportingProperties();
    private MemoryProperties memory = new MemoryProperties();
    private String sourceDir = "src/main/java";
    private String testSourceDir = "src/test/java";
    private String basePackage = "com.aiframework";

    @Data
    public static class LlmProperties {
        private String provider = "openai";
        private OpenAiProperties openai = new OpenAiProperties();
        private ClaudeProperties claude = new ClaudeProperties();
        private GeminiProperties gemini = new GeminiProperties();

        @Data
        public static class OpenAiProperties {
            private String apiKey;
            private String model = "gpt-4o";
            private String baseUrl = "https://api.openai.com/v1";
            private double temperature = 0.2;
            private int maxTokens = 4096;
            private int timeoutSeconds = 60;
        }

        @Data
        public static class ClaudeProperties {
            private String apiKey;
            private String model = "claude-3-5-sonnet-20241022";
            private String baseUrl = "https://api.anthropic.com";
            private double temperature = 0.2;
            private int maxTokens = 4096;
            private int timeoutSeconds = 60;
        }

        @Data
        public static class GeminiProperties {
            private String apiKey;
            private String model = "gemini-1.5-pro";
            private String baseUrl = "https://generativelanguage.googleapis.com";
            private double temperature = 0.2;
            private int maxTokens = 4096;
            private int timeoutSeconds = 60;
        }
    }

    @Data
    public static class PlaywrightProperties {
        private String browserType = "chromium";
        private boolean headless = true;
        private boolean tracing = true;
        private boolean screenshots = true;
        private boolean videos = false;
        private int defaultTimeoutMs = 30000;
        private int navigationTimeoutMs = 60000;
        private String baseUrl;
        private String screenshotDir = "target/screenshots";
        private String traceDir = "target/traces";
        private String videoDir = "target/videos";
    }

    @Data
    public static class GitProperties {
        private String repoPath = ".";
        private String defaultBranch = "main";
        private String authorName = "AI Test Framework";
        private String authorEmail = "ai@testframework.com";
    }

    @Data
    public static class GithubProperties {
        private String token;
        private String owner;
        private String repo;
        private String apiBaseUrl = "https://api.github.com";
    }

    @Data
    public static class HealingProperties {
        private boolean enabled = true;
        private int maxHealingAttempts = 3;
        private double minConfidenceThreshold = 0.7;
        private boolean autoCommit = true;
        private boolean autoCreatePr = true;
    }

    @Data
    public static class ReportingProperties {
        private String allureResultsDir = "target/allure-results";
        private String reportDir = "target/allure-report";
        private boolean attachScreenshots = true;
        private boolean attachDomSnapshots = true;
        private boolean attachHealingLog = true;
    }

    @Data
    public static class MemoryProperties {
        private String filePath = "target/ai-memory.json";
    }
}
