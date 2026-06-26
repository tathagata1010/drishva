package com.drishva.engine.llm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.drishva.engine.llm.LlmClient.LlmRequest;
import com.drishva.engine.llm.LlmClient.LlmResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

class MultiModelLlmClientTest {

    private static final LlmRequest REQ = LlmRequest.of("sys", "hi");

    private static LlmClient ok(String model) {
        return req -> new LlmResponse("ok", model);
    }

    private static LlmClient failing() {
        return req -> {
            throw new LlmException("boom", new RuntimeException("rate limited"));
        };
    }

    @Test
    void usesFirstProviderWhenItSucceeds() {
        MultiModelLlmClient router =
                new MultiModelLlmClient(
                        List.of(
                                new MultiModelLlmClient.Delegate("groq", ok("groq-model")),
                                new MultiModelLlmClient.Delegate("nvidia", ok("nvidia-model"))));
        assertEquals("groq-model", router.complete(REQ).model());
    }

    @Test
    void failsOverToNextProviderOnError() {
        MultiModelLlmClient router =
                new MultiModelLlmClient(
                        List.of(
                                new MultiModelLlmClient.Delegate("groq", failing()),
                                new MultiModelLlmClient.Delegate("nvidia", ok("nvidia-model"))));
        assertEquals("nvidia-model", router.complete(REQ).model());
    }

    @Test
    void throwsWhenAllProvidersFail() {
        MultiModelLlmClient router =
                new MultiModelLlmClient(
                        List.of(
                                new MultiModelLlmClient.Delegate("groq", failing()),
                                new MultiModelLlmClient.Delegate("nvidia", failing())));
        LlmException ex = assertThrows(LlmException.class, () -> router.complete(REQ));
        assertTrue(ex.getMessage().contains("All LLM providers failed"));
    }

    @Test
    void rejectsEmptyChain() {
        assertThrows(IllegalArgumentException.class, () -> new MultiModelLlmClient(List.of()));
    }
}
