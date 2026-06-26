package com.drishva.engine.llm;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Groq provider — an OpenAI-compatible endpoint known for very low latency. Models at
 * https://console.groq.com/. Instantiated by {@code LlmConfig}; the key comes from env / Secret
 * Manager, never committed.
 */
public class GroqLlmClient extends OpenAiCompatibleLlmClient {

    public GroqLlmClient(ObjectMapper mapper, String baseUrl, String apiKey, String model) {
        super(mapper, baseUrl, apiKey, model, "groq");
    }
}
