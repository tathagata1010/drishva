package com.drishva.engine.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Shared implementation of {@link LlmClient} for any OpenAI-compatible {@code /chat/completions}
 * endpoint (NVIDIA NIM, Groq, OpenAI, Together, …). Providers differ only by base URL, key, and
 * model id, so they reuse this one client rather than duplicating request/parse logic.
 *
 * <p>Constructed by {@code LlmConfig} (not a Spring bean itself) so the {@link MultiModelLlmClient}
 * can hold several instances at once.
 */
public class OpenAiCompatibleLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleLlmClient.class);

    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;
    private final String providerLabel;

    public OpenAiCompatibleLlmClient(
            ObjectMapper mapper, String baseUrl, String apiKey, String model, String providerLabel) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        this.providerLabel = providerLabel;
        log.info("{} LLM client ready (model={})", providerLabel, model);
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("temperature", request.temperature());
        if (request.maxTokens() != null) {
            body.put("max_tokens", request.maxTokens());
        }

        ArrayNode messages = body.putArray("messages");
        if (request.system() != null && !request.system().isBlank()) {
            messages.addObject().put("role", "system").put("content", request.system());
        }
        messages.addObject().put("role", "user").put("content", request.prompt());

        try {
            String raw =
                    restClient
                            .post()
                            .uri("/chat/completions")
                            .header("Authorization", "Bearer " + apiKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(mapper.writeValueAsString(body))
                            .retrieve()
                            .body(String.class);

            JsonNode root = mapper.readTree(raw);
            String text = root.path("choices").path(0).path("message").path("content").asText("");
            return new LlmResponse(text, providerLabel + ":" + model);
        } catch (Exception e) {
            throw new LlmException(providerLabel + " call failed", e);
        }
    }

    public String providerLabel() {
        return providerLabel;
    }
}
