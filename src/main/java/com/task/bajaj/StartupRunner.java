package com.task.bajaj;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

@Component
public class StartupRunner implements ApplicationRunner {

    private final WebClient client;

    @Value("${app.generate-url}")
    private String generateUrl;

    @Value("${app.test-url}")
    private String testUrl;

    @Value("${app.name}")
    private String name;

    @Value("${app.regno}")
    private String regNo;

    @Value("${app.email}")
    private String email;

    @Value("${app.auth-prefix:Bearer}")
    private String authPrefix;

    public StartupRunner(WebClient client) {
        this.client = client;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println("Starting Bajaj task flow...");

        GenerateRequest req = new GenerateRequest(name, regNo, email);

        GenerateResponse resp = client.post()
                .uri(generateUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(req)
                .retrieve()
                .bodyToMono(GenerateResponse.class)
                .block(Duration.ofSeconds(20));

        if (resp == null || resp.getAccessToken() == null) {
            System.err.println("generateWebhook returned null or invalid response");
            return;
        }

        System.out.println("Received webhook: " + resp.getWebhook());
        String accessToken = resp.getAccessToken();

        // Read SQL query from file (packaged alongside jar)
        String finalQuery = Files.readString(Path.of("FinalQuery.sql"), StandardCharsets.UTF_8);

        // Persist locally just in case
        Files.writeString(Path.of("FinalQuery.sql"), finalQuery,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

        // Submit with fallback logic
        boolean submitted = false;
        try {
            submitted = trySubmit(accessToken, authPrefix, finalQuery);
        } catch (WebClientResponseException.Unauthorized e) {
            System.out.println("Got 401 with prefix '" + authPrefix + "'. Retrying with raw token...");
            submitted = trySubmit(accessToken, "", finalQuery);
        }

        if (!submitted) {
            System.err.println("Submission failed after retries.");
        }
    }

    private boolean trySubmit(String token, String prefix, String finalQuery) {
        String authHeader = (prefix != null && !prefix.isBlank())
                ? prefix + " " + token
                : token;

        System.out.println("Trying Authorization: " + authHeader);

        Map<String, String> body = Map.of("finalQuery", finalQuery);

        try {
            String submitResp = client.post()
                    .uri(testUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, authHeader)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block(Duration.ofSeconds(20));

            System.out.println("Submission response: " + submitResp);
            return true;
        } catch (WebClientResponseException.Unauthorized e) {
            throw e; // bubble up for retry
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // DTOs
    public static record GenerateRequest(String name, String regNo, String email) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class GenerateResponse {
        private String webhook;

        @com.fasterxml.jackson.annotation.JsonProperty("access_token")
        private String accessToken;

        public GenerateResponse() {}

        public String getWebhook() { return webhook; }
        public void setWebhook(String webhook) { this.webhook = webhook; }

        public String getAccessToken() { return accessToken; }
        public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
    }
}
