package com.drishva.engine.llm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Placeholder LLM implementation used until a real provider is wired in (its own PR).
 *
 * <p>Active by default ({@code drishva.llm.provider=noop}) so the engine boots without external keys.
 */
@Component
@ConditionalOnProperty(name = "drishva.llm.provider", havingValue = "noop", matchIfMissing = true)
public class NoopLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(NoopLlmClient.class);

    @Override
    public LlmResponse complete(LlmRequest request) {
        log.warn("NoopLlmClient invoked — no real LLM provider configured. Returning stub response.");
        return new LlmResponse("[noop-llm] no provider configured", "noop");
    }
}
