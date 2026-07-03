package com.aiframework.api;

import com.aiframework.events.FailureDetectedEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Slf4j
@SpringBootTest
public abstract class BaseAPITest {

    @Value("${framework.playwright.base-url:http://localhost:3000}")
    protected String baseUrl;

    @Autowired
    protected ApplicationEventPublisher eventPublisher;

    @Autowired
    protected ObjectMapper objectMapper;

    protected HttpClient httpClient;
    protected String currentTestName;
    protected String currentMethodName;

    @BeforeMethod(alwaysRun = true)
    public void setUpApiClient(Method method) {
        currentMethodName = method.getName();
        currentTestName = method.getName();
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        log.info("API test setup complete for: {}", currentTestName);
    }

    @AfterMethod(alwaysRun = true)
    public void tearDownApiClient() {
        httpClient = null;
    }

    protected ApiResponse doPost(String path, Object body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .timeout(Duration.ofSeconds(15))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return new ApiResponse(response.statusCode(), response.body());
    }

    protected void publishApiFailure(String endpoint, int statusCode, String responseBody, Throwable cause) {
        String errorMsg = cause != null ? cause.getMessage() : "HTTP " + statusCode;
        Throwable effectiveCause = cause != null ? cause : new RuntimeException(errorMsg);
        FailureDetectedEvent event = new FailureDetectedEvent(
                this,
                null,
                getModuleName(),
                currentTestName,
                effectiveCause,
                "API_ERROR",
                null,
                null,
                null
        );
        eventPublisher.publishEvent(event);
        log.error("API failure published — endpoint: {}, status: {}, error: {}", endpoint, statusCode, errorMsg);
    }

    protected void assertStatusCode(ApiResponse response, int expected) {
        if (response.status() != expected) {
            String msg = String.format("Expected HTTP %d but got %d. Body: %s", expected, response.status(), response.body());
            log.error(msg);
            publishApiFailure("", response.status(), response.body(), new AssertionError(msg));
            throw new AssertionError(msg);
        }
    }

    protected JsonNode parseBody(ApiResponse response) throws Exception {
        if (response.body() == null || response.body().isBlank()) {
            return objectMapper.createObjectNode();
        }
        return objectMapper.readTree(response.body());
    }

    protected abstract String getModuleName();

    public record ApiResponse(int status, String body) {}
}
