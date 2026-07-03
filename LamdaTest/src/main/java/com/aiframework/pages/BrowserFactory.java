package com.aiframework.pages;

import com.aiframework.config.FrameworkProperties;
import com.microsoft.playwright.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Map;

@Slf4j
@Component
public class BrowserFactory {

    private final FrameworkProperties.PlaywrightProperties props;

    public BrowserFactory(FrameworkProperties frameworkProperties) {
        this.props = frameworkProperties.getPlaywright();
    }

    public Playwright createPlaywright() {
        return Playwright.create();
    }

    public Browser createBrowser(Playwright playwright) {
        BrowserType.LaunchOptions options = new BrowserType.LaunchOptions()
                .setHeadless(props.isHeadless());

        Browser browser = switch (props.getBrowserType().toLowerCase()) {
            case "firefox" -> playwright.firefox().launch(options);
            case "webkit" -> playwright.webkit().launch(options);
            default -> playwright.chromium().launch(options);
        };

        log.info("Launched {} browser (headless={})", props.getBrowserType(), props.isHeadless());
        return browser;
    }

    public BrowserContext createContext(Browser browser, String testName) {
        Browser.NewContextOptions contextOptions = new Browser.NewContextOptions()
                .setBaseURL(props.getBaseUrl());

        if (props.isVideos()) {
            contextOptions.setRecordVideoDir(Path.of(props.getVideoDir()));
        }

        BrowserContext context = browser.newContext(contextOptions);
        context.setDefaultTimeout(props.getDefaultTimeoutMs());
        context.setDefaultNavigationTimeout(props.getNavigationTimeoutMs());

        if (props.isTracing()) {
            context.tracing().start(new Tracing.StartOptions()
                    .setScreenshots(true)
                    .setSnapshots(true)
                    .setSources(false));
        }

        log.debug("Created browser context for test: {}", testName);
        return context;
    }

    public void stopTracing(BrowserContext context, String testName, boolean failed) {
        if (!props.isTracing()) return;
        try {
            String suffix = failed ? "-FAILED" : "-PASSED";
            String tracePath = props.getTraceDir() + "/" + testName + suffix + ".zip";
            Path dir = Path.of(props.getTraceDir());
            dir.toFile().mkdirs();
            context.tracing().stop(new Tracing.StopOptions().setPath(Path.of(tracePath)));
            log.info("Trace saved: {}", tracePath);
        } catch (Exception e) {
            log.warn("Failed to save trace for {}: {}", testName, e.getMessage());
        }
    }
}
