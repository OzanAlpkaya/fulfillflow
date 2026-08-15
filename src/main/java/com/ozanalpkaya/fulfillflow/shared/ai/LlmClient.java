package com.ozanalpkaya.fulfillflow.shared.ai;

/**
 * The only way any module talks to a language model.
 *
 * <p>No module imports a vendor SDK — the implementation behind this interface
 * is the single place that does, so the provider can be swapped without any
 * caller changing. {@code DisabledLlmClient} is the default implementation,
 * which is what lets the whole test suite run with no API key.
 *
 * <p>Implementations enforce a hard timeout and a maximum input size. A caller
 * must treat this as best-effort: check {@link #enabled()} to skip the call
 * entirely, and be prepared for {@link LlmUnavailableException} when it is made.
 */
public interface LlmClient {

    /**
     * Whether a call would actually reach a model. Callers use this to avoid
     * asking at all rather than to handle a failure after the fact.
     */
    boolean enabled();

    /** The model this client would use, for the record. */
    String model();

    /**
     * @throws LlmUnavailableException if the client is disabled, the prompt is
     *                                 over the configured size limit, or the
     *                                 provider failed or timed out
     */
    LlmCompletion complete(LlmPrompt prompt);
}
