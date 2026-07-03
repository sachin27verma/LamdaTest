package com.aiframework.api;

import com.aiframework.model.LoginRequest;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.*;
import lombok.extern.slf4j.Slf4j;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

@Slf4j
@Epic("Authentication")
@Feature("Login API")
public class LoginAPITest extends BaseAPITest {

    private static final String LOGIN_PATH = "/auth/login";

    // ─── Positive Tests ──────────────────────────────────────────────────────

    @Test(description = "Valid credentials return 200 with a JWT token")
    @Story("Successful login")
    @Severity(SeverityLevel.BLOCKER)
    public void testValidLoginReturns200WithToken() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("password123").build());

        assertStatusCode(response, 200);

        JsonNode body = parseBody(response);
        Assert.assertNotNull(body.get("token"), "Response must contain 'token' field");
        Assert.assertFalse(body.get("token").asText().isBlank(), "Token must not be empty");
        log.info("Token received: {}...", body.get("token").asText().substring(0, Math.min(10, body.get("token").asText().length())));
    }

    @Test(description = "Response schema contains all required fields")
    @Story("Response schema validation")
    @Severity(SeverityLevel.CRITICAL)
    public void testLoginResponseSchemaIsComplete() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("password123").build());

        assertStatusCode(response, 200);
        JsonNode body = parseBody(response);

        String[] requiredFields = {"token", "userId", "role"};
        for (String field : requiredFields) {
            Assert.assertTrue(body.has(field),
                    "Response body must contain field: " + field + ". Actual body: " + response.body());
        }
    }

    @Test(description = "Logout endpoint returns 200 or 204 when given a valid token")
    @Story("Successful logout")
    @Severity(SeverityLevel.NORMAL)
    public void testLogoutWithValidToken() throws Exception {
        ApiResponse loginResp = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("password123").build());
        assertStatusCode(loginResp, 200);

        String token = parseBody(loginResp).get("token").asText();

        java.net.http.HttpRequest logoutReq = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + "/auth/logout"))
                .header("Authorization", "Bearer " + token)
                .POST(java.net.http.HttpRequest.BodyPublishers.noBody())
                .build();
        java.net.http.HttpResponse<String> logoutResp =
                httpClient.send(logoutReq, java.net.http.HttpResponse.BodyHandlers.ofString());

        boolean accepted = logoutResp.statusCode() == 200 || logoutResp.statusCode() == 204;
        Assert.assertTrue(accepted, "Logout should return 200 or 204, got: " + logoutResp.statusCode());
    }

    // ─── Negative Tests ───────────────────────────────────────────────────────

    @Test(description = "Wrong password returns 401")
    @Story("Failed login — wrong password")
    @Severity(SeverityLevel.CRITICAL)
    public void testWrongPasswordReturns401() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("WRONG").build());
        assertStatusCode(response, 401);
    }

    @Test(description = "Unknown username returns 401 or 404")
    @Story("Failed login — unknown user")
    @Severity(SeverityLevel.CRITICAL)
    public void testUnknownUserReturns401Or404() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("ghost@nowhere.com").password("pass").build());
        boolean isExpected = response.status() == 401 || response.status() == 404;
        Assert.assertTrue(isExpected,
                "Unknown user should return 401 or 404, got: " + response.status());
    }

    // ─── Boundary Tests ───────────────────────────────────────────────────────

    @Test(description = "Empty username returns 400")
    @Story("Failed login — empty username")
    @Severity(SeverityLevel.NORMAL)
    public void testEmptyUsernameReturns400() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("").password("password123").build());
        assertStatusCode(response, 400);
    }

    @Test(description = "Empty password returns 400")
    @Story("Failed login — empty password")
    @Severity(SeverityLevel.NORMAL)
    public void testEmptyPasswordReturns400() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("").build());
        assertStatusCode(response, 400);
    }

    @Test(description = "Null body returns 400")
    @Story("Failed login — null body")
    @Severity(SeverityLevel.NORMAL)
    public void testNullBodyReturns400() throws Exception {
        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + LOGIN_PATH))
                .header("Content-Type", "application/json")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString("{}"))
                .build();
        java.net.http.HttpResponse<String> raw =
                httpClient.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
        boolean isClientError = raw.statusCode() >= 400 && raw.statusCode() < 500;
        Assert.assertTrue(isClientError,
                "Empty JSON body should return 4xx, got: " + raw.statusCode());
    }

    @Test(description = "Username at max boundary (256 chars) returns 400 or 422")
    @Story("Failed login — oversized username")
    @Severity(SeverityLevel.MINOR)
    public void testOversizedUsernameRejected() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("a".repeat(256)).password("password123").build());
        boolean isClientError = response.status() >= 400 && response.status() < 500;
        Assert.assertTrue(isClientError,
                "256-char username should be rejected with 4xx, got: " + response.status());
    }

    @Test(description = "Password at max boundary (256 chars) returns 401 or 422")
    @Story("Failed login — oversized password")
    @Severity(SeverityLevel.MINOR)
    public void testOversizedPasswordRejected() throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username("admin@example.com").password("a".repeat(256)).build());
        boolean isClientError = response.status() >= 400 && response.status() < 500;
        Assert.assertTrue(isClientError,
                "256-char password should be rejected with 4xx, got: " + response.status());
    }

    // ─── Security Tests ───────────────────────────────────────────────────────

    @Test(dataProvider = "sqlInjectionPayloads",
          description = "SQL injection in credentials is rejected safely")
    @Story("Security — SQL injection")
    @Severity(SeverityLevel.CRITICAL)
    public void testSqlInjectionRejected(String username, String password, String label) throws Exception {
        ApiResponse response = doPost(LOGIN_PATH,
                LoginRequest.builder().username(username).password(password).build());
        // Must not return 200 (i.e., must not authenticate the attacker)
        Assert.assertNotEquals(response.status(), 200,
                "SQL injection (" + label + ") must not succeed in logging in");
        log.info("SQL injection '{}' correctly rejected with HTTP {}", label, response.status());
    }

    @Test(description = "Content-Type: text/plain body returns 415 or 400")
    @Story("Security — wrong content type")
    @Severity(SeverityLevel.NORMAL)
    public void testWrongContentTypeRejected() throws Exception {
        java.net.http.HttpRequest request = java.net.http.HttpRequest.newBuilder()
                .uri(java.net.URI.create(baseUrl + LOGIN_PATH))
                .header("Content-Type", "text/plain")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString("username=admin&password=pass"))
                .build();
        java.net.http.HttpResponse<String> raw =
                httpClient.send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
        boolean isClientError = raw.statusCode() >= 400 && raw.statusCode() < 500;
        Assert.assertTrue(isClientError,
                "Non-JSON body should return 4xx, got: " + raw.statusCode());
    }

    // ─── Data Providers ───────────────────────────────────────────────────────

    @DataProvider(name = "sqlInjectionPayloads")
    public Object[][] sqlInjectionPayloads() {
        return new Object[][]{
                {"' OR '1'='1", "anything",         "OR bypass in username"},
                {"admin'--",    "anything",         "comment injection in username"},
                {"admin@x.com", "' OR '1'='1",      "OR bypass in password"},
                {"admin@x.com", "pass'; DROP TABLE users;--", "drop table injection"},
                {"1; SELECT * FROM users", "pass",  "stacked queries in username"},
        };
    }

    @Override
    protected String getModuleName() {
        return "Login";
    }
}
