package com.drishva.engine.llm;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Multi-model router: the "best of all worlds" backend. Holds an ordered list of provider clients
 * and serves each request from the first one that succeeds, automatically failing over to the next
 * on error (rate limits, outages, timeouts). The order encodes preference — put the best/fastest
 * model first; the rest are resilient fallbacks so a single provider can never take the product down.
 *
 * <p>Constructed by {@code LlmConfig} when {@code drishva.llm.provider=multi}. It is provider-agnostic
 * by depending only on {@link LlmClient}, so new providers slot in without touching business logic.
 */
public class MultiModelLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(MultiModelLlmClient.class);

    private final List<Delegate> delegates;

    public MultiModelLlmClient(List<Delegate> delegates) {
        if (delegates == null || delegates.isEmpty()) {
            throw new IllegalArgumentException("MultiModelLlmClient needs at least one delegate");
        }
        this.delegates = List.copyOf(delegates);
        log.info("Multi-model LLM router active (order: {})", names());
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        LlmException last = null;
        for (Delegate d : delegates) {
            try {
                LlmResponse response = d.client().complete(request);
                if (last != null) {
                    log.info("Recovered via fallback provider '{}'", d.name());
                }
                return response;
            } catch (LlmException e) {
                log.warn("Provider '{}' failed ({}); trying next", d.name(), rootMessage(e));
                last = e;
            } catch (RuntimeException e) {
                log.warn("Provider '{}' errored ({}); trying next", d.name(), rootMessage(e));
                last = new LlmException("Provider '" + d.name() + "' failed", e);
            }
        }
        throw new LlmException("All LLM providers failed (" + names() + ")", last);
    }

    private String names() {
        return delegates.stream().map(Delegate::name).reduce((a, b) -> a + " → " + b).orElse("");
    }

    private static String rootMessage(Throwable t) {
        Throwable cause = t;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }

    /** A named provider in the fallback chain. */
    public record Delegate(String name, LlmClient client) {}
}
