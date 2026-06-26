package com.drishva.engine.diagnosis;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.drishva.engine.ingestion.VideoStats;
import com.drishva.engine.ingestion.VideoStatsRepository;
import com.drishva.engine.llm.LlmClient;
import com.drishva.engine.llm.LlmClient.LlmRequest;
import com.drishva.engine.llm.LlmClient.LlmResponse;
import com.drishva.engine.niche.NicheAnalysis;
import com.drishva.engine.niche.NicheAnalyzer;
import com.drishva.engine.niche.NicheVideo;
import com.drishva.engine.niche.NicheVideoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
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
                    + "- Read deepContent: the descriptions and transcript excerpts of the creator's "
                    + "videos AND the niche outliers. Analyse the ACTUAL content — opening hook (first "
                    + "lines), structure, pacing, specificity, storytelling — not just the title. Reference "
                    + "SEVERAL specific same-intent successful videos by title + channel + views and explain "
                    + "what their content does that the creator's does not.\n"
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
                    + "\"contentInsights\":{\"creatorContentPatterns\":[\"<what the creator's "
                    + "transcripts/openings actually do>\"],\"nicheContentPatterns\":[\"<what winning "
                    + "same-intent videos do in their first lines/structure>\"],\"openingHookComparison\":"
                    + "\"<compare the creator's opening lines to the outliers'>\",\"whatToBorrow\":"
                    + "[\"<specific content moves to adopt>\"]},"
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
    private final VideoRepository videoRepository;
    private final VideoStatsRepository statsRepository;
    private final NicheVideoRepository nicheVideoRepository;
    private final DiagnosisRepository diagnosisRepository;
    private final PredictionRepository predictionRepository;
    private final String provider;
    private final int creatorContentVideos;
    private final int nicheContentVideos;
    private final int transcriptExcerptChars;
    private final int descriptionExcerptChars;

    public DiagnosisService(
            LlmClient llmClient,
            ObjectMapper mapper,
            PerformanceAnalyzer analyzer,
            NicheAnalyzer nicheAnalyzer,
            CreatorRepository creatorRepository,
            VideoRepository videoRepository,
            VideoStatsRepository statsRepository,
            NicheVideoRepository nicheVideoRepository,
            DiagnosisRepository diagnosisRepository,
            PredictionRepository predictionRepository,
            @Value("${drishva.llm.provider:noop}") String provider,
            @Value("${drishva.diagnosis.content.creator-videos:4}") int creatorContentVideos,
            @Value("${drishva.diagnosis.content.niche-videos:5}") int nicheContentVideos,
            @Value("${drishva.diagnosis.content.transcript-excerpt-chars:700}") int transcriptExcerptChars,
            @Value("${drishva.diagnosis.content.description-excerpt-chars:300}")
                    int descriptionExcerptChars) {
        this.llmClient = llmClient;
        this.mapper = mapper;
        this.analyzer = analyzer;
        this.nicheAnalyzer = nicheAnalyzer;
        this.creatorRepository = creatorRepository;
        this.videoRepository = videoRepository;
        this.statsRepository = statsRepository;
        this.nicheVideoRepository = nicheVideoRepository;
        this.diagnosisRepository = diagnosisRepository;
        this.predictionRepository = predictionRepository;
        this.provider = provider;
        this.creatorContentVideos = creatorContentVideos;
        this.nicheContentVideos = nicheContentVideos;
        this.transcriptExcerptChars = transcriptExcerptChars;
        this.descriptionExcerptChars = descriptionExcerptChars;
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
        ObjectNode deepContent = buildDeepContent(creatorId);

        String prompt = buildPrompt(analysis, niche, deepContent, intent);
        LlmResponse response =
                llmClient.complete(new LlmRequest(SYSTEM, prompt, 0.35, 4000));

        JsonNode parsed = mapper.readTree(extractJson(response.text()));
        persist(creatorId, analysis, niche, deepContent, parsed, response.model());
    }

    private String buildPrompt(
            ChannelAnalysis analysis, NicheAnalysis niche, ObjectNode deepContent, String intent)
            throws Exception {
        ObjectNode root = mapper.createObjectNode();
        root.put(
                "statedIntent",
                intent == null || intent.isBlank() ? "(not provided — infer provisional identity)" : intent);
        root.set("channelAnalysis", mapper.valueToTree(analysis));
        root.set("nicheReality", mapper.valueToTree(niche));
        root.set("deepContent", deepContent);
        if (analysis.thinData()) {
            root.put(
                    "guidance",
                    "Channel data is thin. Give the strongest supportable observation and state what more "
                            + "data would reveal. Do not fabricate.");
        }
        if (niche.sampleSize() == 0) {
            root.put("nicheGuidance", "No niche data available — base the diagnosis on the channel only.");
        }
        return "Diagnose this channel. Use ONLY the numbers, titles and content provided. Read the "
                + "deepContent transcripts/descriptions and analyse the ACTUAL hooks, opening lines, "
                + "structure and substance. Reference several specific same-intent successful videos by "
                + "title + channel + views and explain precisely what they do that the creator does not. "
                + "Give concrete before/after rewrites. Generic advice is unacceptable.\n"
                + mapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }

    /**
     * Assembles the actual content (descriptions + transcript excerpts) of the creator's best videos
     * and the top niche outliers — the substance the model reasons over beyond titles/metrics.
     */
    private ObjectNode buildDeepContent(UUID creatorId) {
        ObjectNode dc = mapper.createObjectNode();

        // Creator's videos, richest-performing first.
        List<Video> videos = videoRepository.findByCreatorId(creatorId);
        record Ranked(Video v, long views, double retentionPct) {}
        List<Ranked> ranked = new java.util.ArrayList<>();
        for (Video v : videos) {
            VideoStats s = statsRepository.findFirstByVideoIdOrderByCapturedAtDesc(v.getId()).orElse(null);
            long views = s == null || s.getViews() == null ? 0 : s.getViews();
            double ret =
                    s == null || s.getAvgViewPct() == null ? 0 : s.getAvgViewPct().doubleValue() * 100.0;
            ranked.add(new Ranked(v, views, ret));
        }
        ranked.sort(Comparator.comparingLong(Ranked::views).reversed());

        ArrayNode creatorArr = dc.putArray("creatorVideos");
        ranked.stream()
                .limit(creatorContentVideos)
                .forEach(
                        r -> {
                            ObjectNode o = creatorArr.addObject();
                            o.put("title", r.v().getTitle());
                            o.put("views", r.views());
                            o.put("retentionPct", Math.round(r.retentionPct() * 100.0) / 100.0);
                            o.put("description", truncate(r.v().getDescription(), descriptionExcerptChars));
                            o.put("transcriptExcerpt", truncate(r.v().getTranscript(), transcriptExcerptChars));
                        });

        // Top niche outliers with their actual content.
        ArrayNode nicheArr = dc.putArray("nicheVideos");
        nicheVideoRepository.findByCreatorId(creatorId).stream()
                .filter(n -> n.getViews() != null)
                .sorted(Comparator.comparingLong(NicheVideo::getViews).reversed())
                .limit(nicheContentVideos)
                .forEach(
                        n -> {
                            ObjectNode o = nicheArr.addObject();
                            o.put("title", n.getTitle());
                            o.put("channel", n.getChannelTitle());
                            o.put("views", n.getViews());
                            o.put(
                                    "outlierRatio",
                                    n.getOutlierRatio() == null ? 0 : n.getOutlierRatio().doubleValue());
                            o.put("description", truncate(n.getDescription(), descriptionExcerptChars));
                            o.put("transcriptExcerpt", truncate(n.getTranscript(), transcriptExcerptChars));
                        });
        return dc;
    }

    private static String truncate(String s, int max) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    private void persist(
            UUID creatorId,
            ChannelAnalysis analysis,
            NicheAnalysis niche,
            ObjectNode deepContent,
            JsonNode parsed,
            String model)
            throws Exception {
        int version =
                diagnosisRepository
                        .findFirstByCreatorIdOrderByVersionDesc(creatorId)
                        .map(d -> d.getVersion() + 1)
                        .orElse(1);

        // Store a self-contained artifact: deterministic evidence (own + niche + content) + narration.
        ObjectNode body = mapper.createObjectNode();
        body.set("evidence", mapper.valueToTree(analysis));
        body.set("nicheEvidence", mapper.valueToTree(niche));
        body.set("deepContent", deepContent);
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
