package com.task.bajaj.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class GenerateWebhookResponse {
    @JsonProperty("webhook")
    private String webhookURL;
    private String accessToken;

    public GenerateWebhookResponse(String webhookURL, String accessToken) {
        this.webhookURL = webhookURL;
        this.accessToken = accessToken;
    }

    public String getWebhookURL() {
        return webhookURL;
    }

    public void setWebhookURL(String webhookURL) {
        this.webhookURL = webhookURL;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }
}