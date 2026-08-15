package com.ozanalpkaya.fulfillflow.shared.ai;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * The client you get when no model is configured — <strong>the default</strong>.
 *
 * <p>{@code matchIfMissing = true} is the important part: with no configuration
 * at all this is the bean that exists, so the application starts and the test
 * suite runs without an API key. Every feature built on {@link LlmClient} has to
 * work against this one.
 */
@Component
@ConditionalOnProperty(
        prefix = "fulfillflow.ai",
        name = "enabled",
        havingValue = "false",
        matchIfMissing = true
)
public class DisabledLlmClient implements LlmClient {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public String model() {
        return "disabled";
    }

    @Override
    public LlmCompletion complete(LlmPrompt prompt) {
        throw new LlmUnavailableException(
                "LLM support is disabled (fulfillflow.ai.enabled=false)"
        );
    }
}
