package com.ozanalpkaya.fulfillflow.shared.ai;

/**
 * What the model answered, and which model answered it.
 *
 * <p>The model is carried back rather than assumed by the caller, so an
 * assessment records the model that actually produced the advice.
 */
public record LlmCompletion(String model, String text) {
}
