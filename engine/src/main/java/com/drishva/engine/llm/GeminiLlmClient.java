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
 * Google Gemini implementation of {@link LlmClient} (Generative Language API).
 *
 * <p>Requests JSON output, which suits structured tasks like theme classification. Instantiated by
 * {@code LlmConfig}; the API key comes from env / Secret Manager, never committed.
 */
public class GeminiLlmClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiLlmClient.class);
    private static final String BASE = "https://generativelanguage.googleapis.com/v1beta";

    private final RestClient restClient;
    private final ObjectMapper mapper;
    private final String apiKey;
    private final String model;

    public GeminiLlmClient(ObjectMapper mapper, String apiKey, String model) {
        this.restClient = RestClient.builder().baseUrl(BASE).build();
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        log.info("Gemini LLM client ready (model={})", model);
    }

    @Override
    public LlmResponse complete(LlmRequest request) {
        ObjectNode body = mapper.createObjectNode();

        if (request.system() != null && !request.system().isBlank()) {
            ObjectNode sys = body.putObject("system_instruction");
            sys.putArray("parts").addObject().put("text", request.system());
        }

        ArrayNode contents = body.putArray("contents");
        ObjectNode userTurn = contents.addObject();
        userTurn.put("role", "user");
        userTurn.putArray("parts").addObject().put("text", request.prompt());

        ObjectNode gen = body.putObject("generationConfig");
        gen.put("temperature", request.temperature());
        gen.put("responseMimeType", "application/json");
        if (request.maxTokens() != null) {
            gen.put("maxOutputTokens", request.maxTokens());
        }

        try {
            String raw =
                    restClient
                            .post()
                            .uri(b -> b.path("/models/" + model + ":generateContent")
                                    .queryParam("key", apiKey)
                                    .build())
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(mapper.writeValueAsString(body))
                            .retrieve()
                            .body(String.class);

            JsonNode root = mapper.readTree(raw);
            String text =
                    root.path("candidates")
                            .path(0)
                            .path("content")
                            .path("parts")
                            .path(0)
                            .path("text")
                            .asText("");
            return new LlmResponse(text, model);
        } catch (Exception e) {
            throw new LlmException("Gemini call failed", e);
        }
    }
}
