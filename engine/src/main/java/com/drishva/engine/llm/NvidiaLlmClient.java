package com.drishva.engine.llm;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * NVIDIA NIM provider — an OpenAI-compatible endpoint. Free models at https://build.nvidia.com/.
 * Instantiated by {@code LlmConfig}; the API key comes from env / Secret Manager, never committed.
 */
public class NvidiaLlmClient extends OpenAiCompatibleLlmClient {

    public NvidiaLlmClient(ObjectMapper mapper, String baseUrl, String apiKey, String model) {
        super(mapper, baseUrl, apiKey, model, "nvidia");
    }
}
