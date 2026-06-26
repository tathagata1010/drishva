package com.drishva.engine.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Placeholder LLM implementation used when no real provider is configured, so the engine boots and
 * runs (returning a stub) without external keys. Instantiated by {@code LlmConfig}.
 */
public class NoopLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(NoopLlmClient.class);

    @Override
    public LlmResponse complete(LlmRequest request) {
        log.warn("NoopLlmClient invoked — no real LLM provider configured. Returning stub response.");
        return new LlmResponse("[noop-llm] no provider configured", "noop");
    }
}
