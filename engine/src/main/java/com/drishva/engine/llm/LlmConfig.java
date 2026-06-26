package com.drishva.engine.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Single source of truth for which {@link LlmClient} the engine uses, selected by {@code
 * drishva.llm.provider}:
 *
 * <ul>
 *   <li>{@code noop} (default) — stub, boots without keys.
 *   <li>{@code groq} / {@code nvidia} / {@code gemini} — a single provider.
 *   <li>{@code multi} — a {@link MultiModelLlmClient} fallback chain across every configured
 *       provider, ordered by {@code drishva.llm.multi.order} (best model first).
 * </ul>
 *
 * <p>Centralising construction here lets the multi-model router hold several providers at once —
 * something per-provider {@code @ConditionalOnProperty} beans could not do.
 */
@Configuration
public class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    @Bean
    LlmClient llmClient(
            ObjectMapper mapper,
            @Value("${drishva.llm.provider:noop}") String provider,
            @Value("${drishva.llm.multi.order:groq,nvidia,gemini}") String multiOrder,
            @Value("${drishva.llm.groq.base-url:https://api.groq.com/openai/v1}") String groqBase,
            @Value("${drishva.llm.groq.api-key:}") String groqKey,
            @Value("${drishva.llm.groq.model:llama-3.3-70b-versatile}") String groqModel,
            @Value("${drishva.llm.nvidia.base-url:https://integrate.api.nvidia.com/v1}") String nvidiaBase,
            @Value("${drishva.llm.nvidia.api-key:}") String nvidiaKey,
            @Value("${drishva.llm.nvidia.model:meta/llama-3.3-70b-instruct}") String nvidiaModel,
            @Value("${drishva.llm.gemini.api-key:}") String geminiKey,
            @Value("${drishva.llm.gemini.model:gemini-2.0-flash}") String geminiModel) {

        // Factories that only build a provider when its key is present.
        Map<String, Supplier<LlmClient>> factories = new LinkedHashMap<>();
        if (!groqKey.isBlank()) {
            factories.put("groq", () -> new GroqLlmClient(mapper, groqBase, groqKey, groqModel));
        }
        if (!nvidiaKey.isBlank()) {
            factories.put("nvidia", () -> new NvidiaLlmClient(mapper, nvidiaBase, nvidiaKey, nvidiaModel));
        }
        if (!geminiKey.isBlank()) {
            factories.put("gemini", () -> new GeminiLlmClient(mapper, geminiKey, geminiModel));
        }

        String selected = provider == null ? "noop" : provider.trim().toLowerCase();

        if ("multi".equals(selected)) {
            List<MultiModelLlmClient.Delegate> chain = new ArrayList<>();
            for (String name : multiOrder.split(",")) {
                String key = name.trim().toLowerCase();
                Supplier<LlmClient> factory = factories.get(key);
                if (factory != null) {
                    chain.add(new MultiModelLlmClient.Delegate(key, factory.get()));
                }
            }
            if (!chain.isEmpty()) {
                return new MultiModelLlmClient(chain);
            }
            log.warn("provider=multi but no providers have API keys configured — using noop");
            return new NoopLlmClient();
        }

        Supplier<LlmClient> single = factories.get(selected);
        if (single != null) {
            return single.get();
        }
        if (!"noop".equals(selected)) {
            log.warn("LLM provider '{}' has no API key configured — falling back to noop", selected);
        }
        return new NoopLlmClient();
    }
}
