package com.aiframework.pages;

import com.microsoft.playwright.Page;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class LoginPage extends BasePage {

    // Locator repository — AI self-healing targets these field names
    private static final String USERNAME_FIELD = "[data-testid='username']";
    private static final String PASSWORD_FIELD = "[data-testid='password']";
    private static final String LOGIN_BUTTON   = "[data-testid='login-button']";
    private static final String ERROR_MESSAGE  = "[data-testid='error-message']";
    private static final String SUCCESS_DASH   = "[data-testid='dashboard']";

    public LoginPage(Page page, String baseUrl) {
        super(page, baseUrl);
    }

    @Override
    public String getPagePath() {
        return "/login";
    }

    public void enterUsername(String username) {
        fill(USERNAME_FIELD, username);
    }

    public void enterPassword(String password) {
        fill(PASSWORD_FIELD, password);
    }

    public void clickLogin() {
        click(LOGIN_BUTTON);
    }

    public void login(String username, String password) {
        log.info("Performing login for user: {}", username);
        navigate();
        enterUsername(username);
        enterPassword(password);
        clickLogin();
    }

    public boolean isErrorDisplayed() {
        return isVisible(ERROR_MESSAGE);
    }

    public String getErrorMessage() {
        return getText(ERROR_MESSAGE);
    }

    public boolean isDashboardVisible() {
        return isVisible(SUCCESS_DASH);
    }

    public void waitForDashboard() {
        waitForVisible(SUCCESS_DASH);
    }

    public void waitForErrorMessage() {
        waitForVisible(ERROR_MESSAGE);
    }

    // Locator accessors — used by LocatorHealingAgent to look up field names
    public static String getUsernameLocator()    { return USERNAME_FIELD; }
    public static String getPasswordLocator()    { return PASSWORD_FIELD; }
    public static String getLoginBtnLocator()    { return LOGIN_BUTTON; }
    public static String getErrorMsgLocator()    { return ERROR_MESSAGE; }
}
