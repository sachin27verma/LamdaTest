package com.aiframework.github;

import com.aiframework.config.FrameworkProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class GitHubService {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final FrameworkProperties.GithubProperties props;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;

    public GitHubService(FrameworkProperties frameworkProperties,
                          @Qualifier("objectMapper") ObjectMapper objectMapper) {
        this.props = frameworkProperties.getGithub();
        this.objectMapper = objectMapper;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public String createPullRequest(String branchName, String title, String body) throws IOException {
        if (!isConfigured()) {
            log.warn("GitHub not configured (missing owner/repo/token) — skipping PR creation");
            return "N/A";
        }

        String defaultBranch = "main";
        Map<String, String> payload = Map.of(
                "title", title,
                "body", body != null ? body : "",
                "head", branchName,
                "base", defaultBranch
        );

        String json = objectMapper.writeValueAsString(payload);
        String url = String.format("%s/repos/%s/%s/pulls",
                props.getApiBaseUrl(), props.getOwner(), props.getRepo());

        Request request = new Request.Builder()
                .url(url)
                .header("Authorization", "Bearer " + props.getToken())
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .post(RequestBody.create(json, JSON))
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            String responseBody = response.body() != null ? response.body().string() : "{}";
            if (!response.isSuccessful()) {
                log.error("GitHub PR creation failed HTTP {}: {}", response.code(), responseBody);
                return "N/A";
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(responseBody, Map.class);
            String prUrl = (String) parsed.get("html_url");
            log.info("Pull request created: {}", prUrl);
            return prUrl != null ? prUrl : "N/A";
        }
    }

    public boolean isConfigured() {
        return props.getToken() != null && !props.getToken().isBlank()
                && props.getOwner() != null && !props.getOwner().isBlank()
                && props.getRepo() != null && !props.getRepo().isBlank();
    }
}
