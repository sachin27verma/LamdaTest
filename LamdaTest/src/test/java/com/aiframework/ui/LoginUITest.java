package com.aiframework.ui;

import com.aiframework.pages.LoginPage;
import io.qameta.allure.*;
import lombok.extern.slf4j.Slf4j;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

@Slf4j
@Epic("Authentication")
@Feature("Login")
public class LoginUITest extends BaseUITest {

    private LoginPage loginPage;

    @BeforeMethod(alwaysRun = true, dependsOnMethods = "setUpBrowser")
    public void initPage() {
        loginPage = new LoginPage(page, baseUrl);
    }

    @Test(description = "Valid credentials redirect to dashboard")
    @Story("Successful login")
    @Severity(SeverityLevel.BLOCKER)
    @Description("A user with valid credentials should be redirected to the dashboard after login")
    public void testLoginSuccess() {
        loginPage.login("admin@example.com", "password123");
        loginPage.waitForDashboard();
        Assert.assertTrue(loginPage.isDashboardVisible(),
                "Dashboard should be visible after successful login");
    }

    @Test(description = "Invalid password shows error message")
    @Story("Failed login — wrong password")
    @Severity(SeverityLevel.CRITICAL)
    public void testLoginInvalidPassword() {
        loginPage.login("admin@example.com", "wrongpassword");
        loginPage.waitForErrorMessage();
        Assert.assertTrue(loginPage.isErrorDisplayed(),
                "Error message should be displayed for invalid password");
        String error = loginPage.getErrorMessage();
        Assert.assertFalse(error.isBlank(), "Error message text should not be empty");
    }

    @Test(description = "Invalid username shows error message")
    @Story("Failed login — wrong username")
    @Severity(SeverityLevel.CRITICAL)
    public void testLoginInvalidUsername() {
        loginPage.login("nonexistent@example.com", "password123");
        loginPage.waitForErrorMessage();
        Assert.assertTrue(loginPage.isErrorDisplayed(),
                "Error message should be displayed for unknown username");
    }

    @Test(description = "Empty credentials prevent submission or show validation")
    @Story("Failed login — empty fields")
    @Severity(SeverityLevel.NORMAL)
    public void testLoginEmptyCredentials() {
        loginPage.navigate();
        loginPage.clickLogin();
        boolean hasError = loginPage.isErrorDisplayed();
        boolean stillOnLogin = loginPage.getCurrentUrl().contains("login");
        Assert.assertTrue(hasError || stillOnLogin,
                "Should either show an error or stay on the login page when credentials are empty");
    }

    @Test(description = "Blank password field — boundary: single space")
    @Story("Failed login — boundary")
    @Severity(SeverityLevel.MINOR)
    public void testLoginSpacePassword() {
        loginPage.login("admin@example.com", " ");
        loginPage.waitForErrorMessage();
        Assert.assertTrue(loginPage.isErrorDisplayed(),
                "A single-space password should be rejected");
    }

    @Test(description = "Login page title and URL are correct on load",
          groups = "smoke")
    @Story("Page load")
    @Severity(SeverityLevel.NORMAL)
    public void testLoginPageLoads() {
        loginPage.navigate();
        String url = loginPage.getCurrentUrl();
        Assert.assertTrue(url.contains("login"),
                "URL should contain 'login', got: " + url);
    }

    @Test(dataProvider = "invalidCredentials",
          description = "Multiple invalid credential combinations show errors")
    @Story("Failed login — parameterised")
    @Severity(SeverityLevel.CRITICAL)
    public void testLoginInvalidCredentials(String username, String password, String scenario) {
        log.info("Testing scenario: {}", scenario);
        loginPage.login(username, password);
        loginPage.waitForErrorMessage();
        Assert.assertTrue(loginPage.isErrorDisplayed(),
                "Error expected for scenario: " + scenario);
    }

    @DataProvider(name = "invalidCredentials")
    public Object[][] invalidCredentialsProvider() {
        return new Object[][]{
                {"", "password123",        "Empty username"},
                {"admin@example.com", "",  "Empty password"},
                {"' OR '1'='1",  "any",    "SQL injection attempt"},
                {"a".repeat(256), "pass",  "Username exceeds max length"},
                {"user@test.com", "a".repeat(256), "Password exceeds max length"},
        };
    }

    @Override
    protected String getModuleName() {
        return "Login";
    }

    @Override
    protected String getPageObjectClass() {
        return "com.aiframework.pages.LoginPage";
    }
}
