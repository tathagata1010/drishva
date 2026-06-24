package com.drishva.engine.memory;

import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.drishva.engine.llm.LlmClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Classifies each video into content themes using the LLM, building the creator's stable taxonomy.
 *
 * <p>This is the foundation of the Creator Diagnosis: themes are correlated against performance
 * (views / retention / subscribers) to surface what the audience actually rewards. Skips gracefully
 * when no LLM provider is configured. Idempotent: only classifies videos not yet tagged.
 */
@Service
public class TaxonomyService {

    private static final Logger log = LoggerFactory.getLogger(TaxonomyService.class);

    private static final String SYSTEM =
            "You are a YouTube content taxonomist. For EACH numbered video, classify it into 1-4 "
                    + "concise content themes (each 1-3 words, lowercase) describing what it is really "
                    + "about. Reuse the same label across videos when the theme is the same. Respond "
                    + "ONLY as JSON: {\"videos\":[{\"index\":<number>,\"themes\":"
                    + "[{\"label\":\"...\",\"confidence\":0.0-1.0}]}]}.";

    private final LlmClient llmClient;
    private final ObjectMapper mapper;
    private final VideoRepository videoRepository;
    private final TopicRepository topicRepository;
    private final VideoTopicRepository videoTopicRepository;
    private final String provider;
    private final double minConfidence;
    private final int batchSize;

    public TaxonomyService(
            LlmClient llmClient,
            ObjectMapper mapper,
            VideoRepository videoRepository,
            TopicRepository topicRepository,
            VideoTopicRepository videoTopicRepository,
            @Value("${drishva.llm.provider:noop}") String provider,
            @Value("${drishva.taxonomy.min-confidence:0.5}") double minConfidence,
            @Value("${drishva.taxonomy.batch-size:20}") int batchSize) {
        this.llmClient = llmClient;
        this.mapper = mapper;
        this.videoRepository = videoRepository;
        this.topicRepository = topicRepository;
        this.videoTopicRepository = videoTopicRepository;
        this.provider = provider;
        this.minConfidence = minConfidence;
        this.batchSize = batchSize;
    }

    public void classifyCreator(UUID creatorId) {
        if ("noop".equalsIgnoreCase(provider)) {
            log.warn("No LLM provider configured (drishva.llm.provider=noop) — skipping taxonomy.");
            return;
        }

        List<Video> pending =
                videoRepository.findByCreatorId(creatorId).stream()
                        .filter(v -> !videoTopicRepository.existsByVideoId(v.getId()))
                        .toList();
        if (pending.isEmpty()) {
            log.info("No new videos to classify for creator {}", creatorId);
            return;
        }

        int classified = 0;
        // Batch videos per LLM call (1 call per batchSize) to cut latency/quota at scale, and keep
        // the slow HTTP calls out of any DB transaction.
        for (int i = 0; i < pending.size(); i += batchSize) {
            List<Video> batch = pending.subList(i, Math.min(i + batchSize, pending.size()));
            Map<Integer, List<Theme>> results = classifyBatch(batch);
            for (int j = 0; j < batch.size(); j++) {
                persistThemes(creatorId, batch.get(j), results.getOrDefault(j + 1, List.of()));
                classified++;
            }
        }
        log.info("Classified {} videos for creator {}", classified, creatorId);
    }

    /** One LLM call for a batch of videos. Returns themes keyed by 1-based position in the batch. */
    private Map<Integer, List<Theme>> classifyBatch(List<Video> batch) {
        StringBuilder prompt = new StringBuilder();
        for (int i = 0; i < batch.size(); i++) {
            Video v = batch.get(i);
            prompt.append(i + 1)
                    .append(". Title: ")
                    .append(nullSafe(v.getTitle()))
                    .append("\n   Description: ")
                    .append(truncate(nullSafe(v.getDescription()), 300))
                    .append("\n");
        }
        try {
            LlmClient.LlmResponse response =
                    llmClient.complete(LlmClient.LlmRequest.of(SYSTEM, prompt.toString()));
            return parseBatch(response.text(), mapper);
        } catch (Exception e) {
            log.warn("Batch classification failed for {} videos: {}", batch.size(), e.toString());
            return Map.of();
        }
    }

    private void persistThemes(UUID creatorId, Video video, List<Theme> themes) {
        for (Theme theme : themes) {
            if (theme.confidence() < minConfidence) {
                continue;
            }
            Topic topic = upsertTopic(creatorId, theme.label());
            VideoTopic vt = new VideoTopic();
            vt.setVideoId(video.getId());
            vt.setTopicId(topic.getId());
            vt.setConfidence(BigDecimal.valueOf(theme.confidence()).setScale(3, RoundingMode.HALF_UP));
            videoTopicRepository.save(vt);
        }
    }

    private Topic upsertTopic(UUID creatorId, String label) {
        String slug = slugify(label);
        return topicRepository
                .findByCreatorIdAndSlug(creatorId, slug)
                .orElseGet(
                        () -> {
                            Topic t = new Topic();
                            t.setCreatorId(creatorId);
                            t.setSlug(slug);
                            t.setLabel(label);
                            return topicRepository.save(t);
                        });
    }

    // ── parsing (unit-testable) ──────────────────────────────────────────────

    static List<Theme> parseThemes(String json, ObjectMapper mapper) throws Exception {
        java.util.List<Theme> out = new java.util.ArrayList<>();
        JsonNode root = mapper.readTree(extractJson(json));
        for (JsonNode t : root.path("themes")) {
            String label = t.path("label").asText(null);
            if (label == null || label.isBlank()) {
                continue;
            }
            out.add(new Theme(label.trim().toLowerCase(), t.path("confidence").asDouble(0.0)));
        }
        return out;
    }

    /** Parse a batched response: themes keyed by 1-based video index. */
    static Map<Integer, List<Theme>> parseBatch(String json, ObjectMapper mapper) throws Exception {
        Map<Integer, List<Theme>> out = new HashMap<>();
        JsonNode root = mapper.readTree(extractJson(json));
        for (JsonNode v : root.path("videos")) {
            int index = v.path("index").asInt(-1);
            if (index < 1) {
                continue;
            }
            java.util.List<Theme> themes = new java.util.ArrayList<>();
            for (JsonNode t : v.path("themes")) {
                String label = t.path("label").asText(null);
                if (label == null || label.isBlank()) {
                    continue;
                }
                themes.add(new Theme(label.trim().toLowerCase(), t.path("confidence").asDouble(0.0)));
            }
            out.put(index, themes);
        }
        return out;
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

    static String slugify(String label) {
        return label.trim().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }

    private static String nullSafe(String s) {
        return s == null ? "" : s;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record Theme(String label, double confidence) {}
}
