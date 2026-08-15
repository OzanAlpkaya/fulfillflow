package com.ozanalpkaya.fulfillflow.shared.ai;

/**
 * One request to a language model, in provider-neutral terms.
 *
 * @param system instructions that frame the task
 * @param user   the request itself
 */
public record LlmPrompt(String system, String user) {

    /**
     * Used to enforce the configured input ceiling before a call is made. Chars
     * rather than tokens on purpose — it is a cheap guard against sending
     * something enormous, not an accounting of what a call will cost.
     */
    public int characterCount() {
        return system.length() + user.length();
    }
}
