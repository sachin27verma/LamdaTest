package com.aiframework.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;
import java.nio.file.Paths;

@Slf4j
public abstract class BasePage {

    protected final Page page;
    protected final String baseUrl;
    private static final int RETRY_COUNT = 3;
    private static final int RETRY_DELAY_MS = 500;

    protected BasePage(Page page, String baseUrl) {
        this.page = page;
        this.baseUrl = baseUrl;
    }

    public abstract String getPagePath();

    public void navigate() {
        String url = baseUrl + getPagePath();
        log.debug("Navigating to: {}", url);
        page.navigate(url);
        waitForPageLoad();
    }

    public void waitForPageLoad() {
        page.waitForLoadState();
    }

    protected void click(String locator) {
        log.debug("Clicking: {}", locator);
        retryAction(() -> page.locator(locator).click(), locator);
    }

    protected void fill(String locator, String value) {
        log.debug("Filling '{}' with value (length={})", locator, value != null ? value.length() : 0);
        retryAction(() -> {
            page.locator(locator).clear();
            page.locator(locator).fill(value);
        }, locator);
    }

    protected String getText(String locator) {
        waitForVisible(locator);
        return page.locator(locator).innerText();
    }

    protected boolean isVisible(String locator) {
        try {
            return page.locator(locator).isVisible();
        } catch (Exception e) {
            return false;
        }
    }

    protected void waitForVisible(String locator) {
        page.locator(locator).waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE));
    }

    protected void waitForHidden(String locator) {
        page.locator(locator).waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.HIDDEN));
    }

    protected void waitForUrl(String urlPattern) {
        page.waitForURL(urlPattern);
    }

    protected void selectOption(String locator, String value) {
        log.debug("Selecting '{}' in: {}", value, locator);
        page.locator(locator).selectOption(value);
    }

    public String getCurrentUrl() {
        return page.url();
    }

    protected String getTitle() {
        return page.title();
    }

    public String takeScreenshot(String name) {
        try {
            String dir = "target/screenshots";
            new java.io.File(dir).mkdirs();
            String path = dir + "/" + name + "-" + System.currentTimeMillis() + ".png";
            page.screenshot(new Page.ScreenshotOptions()
                    .setPath(Paths.get(path))
                    .setFullPage(true));
            log.info("Screenshot saved: {}", path);
            return path;
        } catch (Exception e) {
            log.warn("Failed to take screenshot: {}", e.getMessage());
            return null;
        }
    }

    public String getDomSnapshot() {
        try {
            return page.content();
        } catch (Exception e) {
            log.warn("Failed to capture DOM: {}", e.getMessage());
            return "";
        }
    }

    private void retryAction(Runnable action, String locator) {
        Exception lastException = null;
        for (int attempt = 1; attempt <= RETRY_COUNT; attempt++) {
            try {
                waitForVisible(locator);
                action.run();
                return;
            } catch (Exception e) {
                lastException = e;
                log.warn("Action failed on '{}' (attempt {}/{}): {}", locator, attempt, RETRY_COUNT, e.getMessage());
                if (attempt < RETRY_COUNT) {
                    try { Thread.sleep(RETRY_DELAY_MS); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                }
            }
        }
        throw new RuntimeException("Action failed after " + RETRY_COUNT + " attempts on locator: " + locator, lastException);
    }
}
