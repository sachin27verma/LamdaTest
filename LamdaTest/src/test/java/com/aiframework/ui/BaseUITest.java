package com.aiframework.ui;

import com.aiframework.events.FailureDetectedEvent;
import com.aiframework.pages.BrowserFactory;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import io.qameta.allure.Attachment;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.testng.AbstractTestNGSpringContextTests;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

@Slf4j
@SpringBootTest
public abstract class BaseUITest extends AbstractTestNGSpringContextTests {

    @Autowired
    protected BrowserFactory browserFactory;

    @Autowired
    protected ApplicationEventPublisher eventPublisher;

    @Value("${framework.playwright.base-url:https://example.com}")
    protected String baseUrl;

    protected Playwright playwright;
    protected Browser browser;
    protected BrowserContext context;
    protected Page page;
    protected String correlationId;
    protected String testName;

    @BeforeMethod(alwaysRun = true)
    public void setUpBrowser(Method method) {
        correlationId = UUID.randomUUID().toString();
        testName = method.getName();
        log.info("[{}] Starting UI test: {}", correlationId, testName);

        playwright = browserFactory.createPlaywright();
        browser = browserFactory.createBrowser(playwright);
        context = browserFactory.createContext(browser, testName);
        page = context.newPage();

        page.onConsoleMessage(msg -> {
            if ("error".equals(msg.type())) {
                log.warn("[{}] Browser console error: {}", correlationId, msg.text());
            }
        });
    }

    @AfterMethod(alwaysRun = true)
    public void tearDownBrowser(ITestResult result) {
        boolean failed = result.getStatus() == ITestResult.FAILURE;

        if (failed) {
            String screenshotPath = takeScreenshot(testName);
            String domSnapshot = page != null ? page.content() : "";
            publishFailureEvent(result.getThrowable(), screenshotPath, domSnapshot);
            attachScreenshotToAllure(screenshotPath);
        }

        browserFactory.stopTracing(context, testName, failed);

        try { if (page != null)    page.close(); }    catch (Exception ignore) {}
        try { if (context != null) context.close(); } catch (Exception ignore) {}
        try { if (browser != null) browser.close(); } catch (Exception ignore) {}
        try { if (playwright != null) playwright.close(); } catch (Exception ignore) {}

        log.info("[{}] UI test finished: {} — {}",
                correlationId, testName, failed ? "FAILED" : "PASSED");
    }

    private void publishFailureEvent(Throwable cause, String screenshotPath, String domSnapshot) {
        String module = getModuleName();
        eventPublisher.publishEvent(new FailureDetectedEvent(
                this, correlationId, module, testName,
                cause, "LOCATOR",
                screenshotPath, domSnapshot,
                Map.of(
                        "testType", "UI",
                        "pageObjectClass", getPageObjectClass(),
                        "failedLocator", extractFailedLocator(cause),
                        "consoleLogs", ""
                )));
    }

    private String takeScreenshot(String name) {
        if (page == null) return null;
        try {
            String dir = "target/screenshots";
            new java.io.File(dir).mkdirs();
            String path = dir + "/" + name + "-" + System.currentTimeMillis() + ".png";
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(java.nio.file.Paths.get(path))
                    .setFullPage(true));
            return path;
        } catch (Exception e) {
            log.warn("Screenshot failed: {}", e.getMessage());
            return null;
        }
    }

    @Attachment(value = "Screenshot", type = "image/png")
    private byte[] attachScreenshotToAllure(String screenshotPath) {
        if (screenshotPath == null) return new byte[0];
        try {
            return java.nio.file.Files.readAllBytes(java.nio.file.Path.of(screenshotPath));
        } catch (Exception e) {
            return new byte[0];
        }
    }

    private String extractFailedLocator(Throwable t) {
        if (t == null) return "";
        String msg = t.getMessage();
        if (msg == null) return "";
        // Playwright error messages contain the locator in the form: locator('[data-testid=...]')
        int start = msg.indexOf("locator('");
        if (start >= 0) {
            int end = msg.indexOf("')", start + 9);
            if (end > start) return msg.substring(start + 9, end);
        }
        return "";
    }

    protected abstract String getModuleName();

    protected String getPageObjectClass() {
        return "com.aiframework.pages.LoginPage";
    }
}
