package com.ozanalpkaya.fulfillflow.shared.ai;

/**
 * The model could not be reached or could not answer.
 *
 * <p>Never surfaces to an API client. Every caller of {@link LlmClient} has to
 * have a meaningful answer without the model, so this is something to catch and
 * record, not something to propagate.
 */
public class LlmUnavailableException extends RuntimeException {

    public LlmUnavailableException(String message) {
        super(message);
    }

    public LlmUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
