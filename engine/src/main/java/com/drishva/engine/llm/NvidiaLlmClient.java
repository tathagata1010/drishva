package com.drishva.engine.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * NVIDIA NIM implementation of {@link LlmClient} (OpenAI-compatible {@code /chat/completions}).
 *
 * <p>Active when {@code drishva.llm.provider=nvidia}. Free models are available at
 * https://build.nvidia.com/. The API key comes from env / Secret Manager, never committed.
 */
@Component
@ConditionalOnProperty(name = "drishva.llm.provider", havingValue = "nvidia")
public class NvidiaLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(NvidiaLlmClient.class);

    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;

    public NvidiaLlmClient(
            ObjectMapper mapper,
            @Value("${drishva.llm.nvidia.base-url:https://integrate.api.nvidia.com/v1}") String baseUrl,
            @Value("${drishva.llm.nvidia.api-key:}") String apiKey,
            @Value("${drishva.llm.nvidia.model:meta/llama-4-maverick-17b-128e-instruct}") String model) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        log.info("NVIDIA NIM LLM client active (model={})", model);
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
            String text =
                    root.path("choices").path(0).path("message").path("content").asText("");
            return new LlmResponse(text, model);
        } catch (Exception e) {
            throw new LlmException("NVIDIA NIM call failed", e);
        }
    }
}
