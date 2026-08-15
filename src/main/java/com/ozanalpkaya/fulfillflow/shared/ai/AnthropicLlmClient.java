package com.ozanalpkaya.fulfillflow.shared.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The one class in this codebase that imports the Anthropic SDK.
 *
 * <p>Only exists when {@code fulfillflow.ai.enabled=true}, so a build with no
 * credentials never constructs it. Two guards are non-negotiable and both live
 * here: the prompt is refused locally if it exceeds the configured size, and the
 * SDK client carries a hard timeout so a slow model cannot hold a payment open.
 */
@Component
@ConditionalOnProperty(
        prefix = "fulfillflow.ai",
        name = "enabled",
        havingValue = "true"
)
public class AnthropicLlmClient implements LlmClient {

    private static final Logger log =
            LoggerFactory.getLogger(AnthropicLlmClient.class);

    private final AnthropicClient client;
    private final LlmProperties properties;

    public AnthropicLlmClient(LlmProperties properties) {
        this.properties = properties;
        this.client = buildClient(properties);

        log.info(
                "Anthropic client enabled: model={}, timeout={}, maxInputChars={}",
                properties.getModel(),
                properties.getTimeout(),
                properties.getMaxInputCharacters()
        );
    }

    private static AnthropicClient buildClient(LlmProperties properties) {
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder()
                .timeout(properties.getTimeout());

        // Unset is the normal case: the SDK then resolves ANTHROPIC_API_KEY
        // from the environment rather than from a checked-in property.
        if (properties.getApiKey() != null && !properties.getApiKey().isBlank()) {
            return builder.apiKey(properties.getApiKey()).build();
        }

        return builder.fromEnv().build();
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public String model() {
        return properties.getModel();
    }

    @Override
    public LlmCompletion complete(LlmPrompt prompt) {
        requireWithinInputLimit(prompt);

        MessageCreateParams params = MessageCreateParams.builder()
                .model(properties.getModel())
                .maxTokens(properties.getMaxOutputTokens())
                .system(prompt.system())
                .addUserMessage(prompt.user())
                .build();

        try {
            Message response = client.messages().create(params);

            return new LlmCompletion(
                    properties.getModel(),
                    textOf(response)
            );
        } catch (RuntimeException failure) {
            // Includes the SDK's timeout and transport exceptions. The caller
            // has to carry on without advice either way, so everything is
            // funnelled into one type here.
            throw new LlmUnavailableException(
                    "Anthropic call failed: " + failure.getMessage(),
                    failure
            );
        }
    }

    private void requireWithinInputLimit(LlmPrompt prompt) {
        int limit = properties.getMaxInputCharacters();

        if (prompt.characterCount() > limit) {
            throw new LlmUnavailableException(
                    "Prompt is %d characters, over the %d character limit"
                            .formatted(prompt.characterCount(), limit)
            );
        }
    }

    private String textOf(Message response) {
        return response.content()
                .stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .reduce("", String::concat)
                .trim();
    }
}
