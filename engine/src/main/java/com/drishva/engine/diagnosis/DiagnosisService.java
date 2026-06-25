package com.drishva.engine.diagnosis;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.llm.LlmClient;
import com.drishva.engine.llm.LlmClient.LlmRequest;
import com.drishva.engine.llm.LlmClient.LlmResponse;
import com.drishva.engine.niche.NicheAnalysis;
import com.drishva.engine.niche.NicheAnalyzer;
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
            "You are a world-class YouTube strategist writing a premium channel Diagnosis a serious "
                    + "creator would pay thousands of dollars for. You quantify the GAP between (a) what the "
                    + "creator BELIEVES, (b) what their OWN audience rewards, and (c) what the wider NICHE "
                    + "rewards right now, and you make every point concrete, specific, and example-driven.\n"
                    + "NON-NEGOTIABLE RULES FOR SPECIFICITY:\n"
                    + "- Quote the creator's REAL video titles verbatim (from topVideos/bottomVideos) when "
                    + "making a point — never describe a video generically.\n"
                    + "- Cite EXACT numbers from the data (views, % lift, retention %, outlier ratios). Never "
                    + "use vague words like 'many', 'better', or 'a lot' without a number behind them.\n"
                    + "- Decode each niche outlier title into the SPECIFIC mechanism it uses (e.g. curiosity "
                    + "gap, concrete number, high stakes, transformation promise, contrarian claim, emotional "
                    + "trigger, time-bound urgency) and name the example title + channel + views that proves "
                    + "it.\n"
                    + "- For EVERY hypothesis, include concrete before→after title REWRITES: take one of the "
                    + "creator's real titles and rewrite it using a decoded niche hook, with a one-line "
                    + "rationale for why it should win.\n"
                    + "- Be adversarial about confounders (recency, thumbnail, promotion, topic, timing) and "
                    + "state whether each claim survives adjustment.\n"
                    + "- Surface exactly ONE blind spot, then explain it in a detailed paragraph that cites "
                    + "specific titles and numbers.\n"
                    + "- NEVER invent numbers or titles not present in the data. If data is thin, say so "
                    + "plainly instead of overclaiming.\n"
                    + "Respond ONLY as JSON with this shape: {\"headline\":\"<punchy one-liner the creator "
                    + "will feel>\",\"part1_stated\":[\"...\"],\"part2_data\":[{\"claim\":\"...\","
                    + "\"metric\":\"views|retention|subs\",\"comparison\":\"+N% vs channel average\","
                    + "\"sampleSize\":<int>,\"example\":\"Your video \\\"<real title>\\\" got <N> views "
                    + "(<N>% vs your average)\",\"whyItMatters\":\"<specific reasoning>\","
                    + "\"counterfactuals\":[\"...\"]}],\"nicheReality\":{\"decodedHooks\":[{\"hook\":\"...\","
                    + "\"exampleTitle\":\"<real niche title>\",\"channel\":\"...\",\"views\":<N>,"
                    + "\"whyItWorks\":\"...\"}],\"creatorVsNiche\":\"<compare the creator's real titles to "
                    + "the niche's>\",\"gapsToExploit\":[\"<specific, concrete opportunity>\"]},"
                    + "\"blindSpot\":\"<one sentence>\",\"blindSpotExplanation\":\"<detailed paragraph with "
                    + "specific titles and numbers>\",\"hypotheses\":[{\"statement\":\"...\","
                    + "\"confidence\":0.0-1.0,\"evidence\":[\"<concrete numbers>\"],\"exampleRewrites\":"
                    + "[{\"before\":\"<creator's real title>\",\"after\":\"<rewrite using a decoded hook>\","
                    + "\"rationale\":\"...\"}],\"alternativesConsidered\":[\"...\"],\"suggestedTest\":\"...\","
                    + "\"expectedImpact\":\"<specific, quantified expectation>\","
                    + "\"predictedMetric\":\"views|retention|subs\",\"predictedValue\":<number>}]}.";

    private final LlmClient llmClient;
    private final ObjectMapper mapper;
    private final PerformanceAnalyzer analyzer;
    private final NicheAnalyzer nicheAnalyzer;
    private final CreatorRepository creatorRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final PredictionRepository predictionRepository;
    private final String provider;

    public DiagnosisService(
            LlmClient llmClient,
            ObjectMapper mapper,
            PerformanceAnalyzer analyzer,
            NicheAnalyzer nicheAnalyzer,
            CreatorRepository creatorRepository,
            DiagnosisRepository diagnosisRepository,
            PredictionRepository predictionRepository,
            @Value("${drishva.llm.provider:noop}") String provider) {
        this.llmClient = llmClient;
        this.mapper = mapper;
        this.analyzer = analyzer;
        this.nicheAnalyzer = nicheAnalyzer;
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

        NicheAnalysis niche = nicheAnalyzer.analyze(creatorId);

        String prompt = buildPrompt(analysis, niche, intent);
        LlmResponse response =
                llmClient.complete(new LlmRequest(SYSTEM, prompt, 0.35, 3000));

        JsonNode parsed = mapper.readTree(extractJson(response.text()));
        persist(creatorId, analysis, niche, parsed, response.model());
    }

    private String buildPrompt(ChannelAnalysis analysis, NicheAnalysis niche, String intent)
            throws Exception {
        ObjectNode root = mapper.createObjectNode();
        root.put(
                "statedIntent",
                intent == null || intent.isBlank() ? "(not provided — infer provisional identity)" : intent);
        root.set("channelAnalysis", mapper.valueToTree(analysis));
        root.set("nicheReality", mapper.valueToTree(niche));
        if (analysis.thinData()) {
            root.put(
                    "guidance",
                    "Channel data is thin. Give the strongest supportable observation and state what more "
                            + "data would reveal. Do not fabricate.");
        }
        if (niche.sampleSize() == 0) {
            root.put("nicheGuidance", "No niche data available — base the diagnosis on the channel only.");
        }
        return "Diagnose this channel. Use ONLY the numbers and titles provided — quote the "
                + "creator's real video titles verbatim and cite exact figures. Decode the niche outlier "
                + "titles into specific hooks, compare them to the creator's own titles, and give concrete "
                + "before/after title rewrites. Be detailed and specific; generic advice is unacceptable.\n"
                + mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }

    private void persist(
            UUID creatorId,
            ChannelAnalysis analysis,
            NicheAnalysis niche,
            JsonNode parsed,
            String model)
            throws Exception {
        int version =
                diagnosisRepository
                        .findFirstByCreatorIdOrderByVersionDesc(creatorId)
                        .map(d -> d.getVersion() + 1)
                        .orElse(1);

        // Store a self-contained artifact: deterministic evidence (own + niche) + the model's narration.
        ObjectNode body = mapper.createObjectNode();
        body.set("evidence", mapper.valueToTree(analysis));
        body.set("nicheEvidence", mapper.valueToTree(niche));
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
                "Stored diagnosis v{} for creator {} ({} hypotheses, {} themes, {} niche videos)",
                version,
                creatorId,
                recorded,
                analysis.themes().size(),
                niche.sampleSize());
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
