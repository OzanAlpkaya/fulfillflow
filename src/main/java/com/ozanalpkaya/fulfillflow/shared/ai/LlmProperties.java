package com.ozanalpkaya.fulfillflow.shared.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * How the LLM client is configured, if it is enabled at all.
 *
 * <p>{@code enabled} defaults to <strong>false</strong>. That is the rule from
 * CLAUDE.md: the build and the whole test suite must pass with no API key, so
 * reaching a model has to be something you opt into, never something you forget
 * to opt out of.
 */
@Component
@ConfigurationProperties(prefix = "fulfillflow.ai")
public class LlmProperties {

    private boolean enabled = false;

    private String model = "claude-opus-5";

    /** Ceiling on the model's own output. */
    private int maxOutputTokens = 1024;

    /**
     * Hard ceiling on what may be sent. A prompt over this is refused locally
     * rather than truncated — silently sending half a prompt would produce
     * confident advice about incomplete evidence.
     */
    private int maxInputCharacters = 8_000;

    /** Hard wall-clock limit on a single call. */
    private Duration timeout = Duration.ofSeconds(20);

    /**
     * Optional. When unset the SDK resolves credentials from the environment
     * ({@code ANTHROPIC_API_KEY}), which is how it is meant to be supplied —
     * Sprint 21 injects it from a Kubernetes secret.
     */
    private String apiKey;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(int maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public int getMaxInputCharacters() {
        return maxInputCharacters;
    }

    public void setMaxInputCharacters(int maxInputCharacters) {
        this.maxInputCharacters = maxInputCharacters;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public void setTimeout(Duration timeout) {
        this.timeout = timeout;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }
}
