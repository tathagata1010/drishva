package com.drishva.engine.diagnosis;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.llm.LlmClient;
import com.drishva.engine.llm.LlmClient.LlmRequest;
import com.drishva.engine.llm.LlmClient.LlmResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Generates the Creator Diagnosis — the product's heart (docs/CREATOR_DIAGNOSIS.md).
 *
 * <p>Pipeline: {@link PerformanceAnalyzer} computes deterministic theme→performance correlations,
 * which (together with the creator's stated intent) are handed to the LLM to narrate the three-part
 * artifact + falsifiable hypotheses. The model only narrates numbers it is given — every claim
 * traces to real analytics. The HTTP call is kept out of any DB transaction; the resulting artifact
 * is stored as a versioned {@link Diagnosis} and each hypothesis is recorded as a {@link Prediction}
 * for the Feedback Engine.
 *
 * <p>Skips gracefully when no LLM provider is configured, and degrades (rather than fabricates) on
 * thin channels.
 */
@Service
public class DiagnosisService {

    private static final Logger log = LoggerFactory.getLogger(DiagnosisService.class);

    private static final String SYSTEM =
            "You are a YouTube channel diagnostician. You quantify the GAP between what a creator "
                    + "believes about their channel and what their audience actually rewards. You are "
                    + "rigorous and adversarial: every data claim must cite a concrete comparative metric "
                    + "and consider confounders (recency, thumbnail, promotion, topic, timing). Surface "
                    + "exactly ONE blind spot — the single most surprising, defensible gap. If the data is "
                    + "thin, say so plainly rather than overclaim. Never invent numbers not provided. "
                    + "Respond ONLY as JSON with this shape: {\"part1_stated\":[\"...\"],"
                    + "\"part2_data\":[{\"claim\":\"...\",\"metric\":\"views|retention|subs\","
                    + "\"comparison\":\"+N% vs channel average\",\"sampleSize\":<int>,"
                    + "\"counterfactuals\":[\"...\"]}],\"blindSpot\":\"<one sentence>\","
                    + "\"hypotheses\":[{\"statement\":\"...\",\"confidence\":0.0-1.0,\"evidence\":[\"...\"],"
                    + "\"alternativesConsidered\":[\"...\"],\"suggestedTest\":\"...\","
                    + "\"predictedMetric\":\"views|retention|subs\",\"predictedValue\":<number>}]}.";

    private final LlmClient llmClient;
    private final ObjectMapper mapper;
    private final PerformanceAnalyzer analyzer;
    private final CreatorRepository creatorRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final PredictionRepository predictionRepository;
    private final String provider;

    public DiagnosisService(
            LlmClient llmClient,
            ObjectMapper mapper,
            PerformanceAnalyzer analyzer,
            CreatorRepository creatorRepository,
            DiagnosisRepository diagnosisRepository,
            PredictionRepository predictionRepository,
            @Value("${drishva.llm.provider:noop}") String provider) {
        this.llmClient = llmClient;
        this.mapper = mapper;
        this.analyzer = analyzer;
        this.creatorRepository = creatorRepository;
        this.diagnosisRepository = diagnosisRepository;
        this.predictionRepository = predictionRepository;
        this.provider = provider;
    }

    /** Produce and store one Diagnosis for the creator. No-op when prerequisites are missing. */
    public void generate(UUID creatorId) throws Exception {
        if ("noop".equalsIgnoreCase(provider)) {
            log.info("LLM provider is 'noop' — skipping diagnosis for creator {}", creatorId);
            return;
        }

        ChannelAnalysis analysis = analyzer.analyze(creatorId);
        if (analysis.analyzedVideos() == 0) {
            log.info("No analyzed videos for creator {} — cannot diagnose yet", creatorId);
            return;
        }

        Creator creator = creatorRepository.findById(creatorId).orElse(null);
        String intent = creator == null ? null : creator.getIntent();

        String prompt = buildPrompt(analysis, intent);
        LlmResponse response =
                llmClient.complete(new LlmRequest(SYSTEM, prompt, 0.3, 1400));

        JsonNode parsed = mapper.readTree(extractJson(response.text()));
        persist(creatorId, analysis, parsed, response.model());
    }

    private String buildPrompt(ChannelAnalysis analysis, String intent) throws Exception {
        ObjectNode root = mapper.createObjectNode();
        root.put(
                "statedIntent",
                intent == null || intent.isBlank() ? "(not provided — infer provisional identity)" : intent);
        root.set("channelAnalysis", mapper.valueToTree(analysis));
        if (analysis.thinData()) {
            root.put(
                    "guidance",
                    "Data is thin. Give the strongest supportable observation and state what more data "
                            + "would reveal. Do not fabricate.");
        }
        return "Diagnose this channel. Use ONLY the numbers provided.\n"
                + mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }

    private void persist(UUID creatorId, ChannelAnalysis analysis, JsonNode parsed, String model)
            throws Exception {
        int version =
                diagnosisRepository
                        .findFirstByCreatorIdOrderByVersionDesc(creatorId)
                        .map(d -> d.getVersion() + 1)
                        .orElse(1);

        // Store a self-contained artifact: deterministic evidence + the model's narration.
        ObjectNode body = mapper.createObjectNode();
        body.set("evidence", mapper.valueToTree(analysis));
        body.set("diagnosis", parsed);
        body.put("model", model);

        Diagnosis diagnosis = new Diagnosis();
        diagnosis.setCreatorId(creatorId);
        diagnosis.setVersion(version);
        diagnosis.setBlindSpot(parsed.path("blindSpot").asText(null));
        diagnosis.setBody(mapper.writeValueAsString(body));
        Diagnosis saved = diagnosisRepository.save(diagnosis);

        int recorded = 0;
        for (JsonNode h : parsed.path("hypotheses")) {
            Prediction p = new Prediction();
            p.setCreatorId(creatorId);
            p.setDiagnosisId(saved.getId());
            p.setSubjectType("hypothesis");
            p.setSubjectRef(h.path("statement").asText(null));
            p.setPredictedMetric(h.path("predictedMetric").asText(null));
            if (h.hasNonNull("predictedValue") && h.path("predictedValue").isNumber()) {
                p.setPredictedValue(BigDecimal.valueOf(h.path("predictedValue").asDouble()));
            }
            p.setModelVersion(model);
            predictionRepository.save(p);
            recorded++;
        }

        log.info(
                "Stored diagnosis v{} for creator {} ({} hypotheses, {} themes analyzed)",
                version,
                creatorId,
                recorded,
                analysis.themes().size());
    }

    /** Tolerate models that wrap JSON in markdown fences or surrounding prose. */
    static String extractJson(String s) {
        if (s == null || s.isBlank()) {
            return "{}";
        }
        String t = s.trim();
        if (t.startsWith("```")) {
            int nl = t.indexOf('\n');
            if (nl >= 0) {
                t = t.substring(nl + 1);
            }
            int fence = t.lastIndexOf("```");
            if (fence >= 0) {
                t = t.substring(0, fence);
            }
            t = t.trim();
        }
        int start = t.indexOf('{');
        int end = t.lastIndexOf('}');
        return (start >= 0 && end > start) ? t.substring(start, end + 1) : t;
    }
}
