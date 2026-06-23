package com.drishva.engine.llm;

/**
 * Vendor-agnostic port for large language model calls.
 *
 * <p>The rest of the engine depends ONLY on this interface, never on a concrete provider, so models
 * can be swapped without touching business logic (see docs/ARCHITECTURE.md cross-cutting decisions).
 */
public interface LlmClient {

    LlmResponse complete(LlmRequest request);

    record LlmRequest(String system, String prompt, double temperature, Integer maxTokens) {
        public static LlmRequest of(String system, String prompt) {
            return new LlmRequest(system, prompt, 0.2, null);
        }
    }

    record LlmResponse(String text, String model) {}
}
