package com.drishva.engine.memory;

import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.drishva.engine.llm.LlmClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
            "You are a YouTube content taxonomist. Classify the video into 1-4 concise content "
                    + "themes describing what it is really about (each 1-3 words, lowercase). "
                    + "Respond ONLY as JSON: {\"themes\":[{\"label\":\"...\",\"confidence\":0.0-1.0}]}.";

    private final LlmClient llmClient;
    private final ObjectMapper mapper;
    private final VideoRepository videoRepository;
    private final TopicRepository topicRepository;
    private final VideoTopicRepository videoTopicRepository;
    private final String provider;
    private final double minConfidence;

    public TaxonomyService(
            LlmClient llmClient,
            ObjectMapper mapper,
            VideoRepository videoRepository,
            TopicRepository topicRepository,
            VideoTopicRepository videoTopicRepository,
            @Value("${drishva.llm.provider:noop}") String provider,
            @Value("${drishva.taxonomy.min-confidence:0.5}") double minConfidence) {
        this.llmClient = llmClient;
        this.mapper = mapper;
        this.videoRepository = videoRepository;
        this.topicRepository = topicRepository;
        this.videoTopicRepository = videoTopicRepository;
        this.provider = provider;
        this.minConfidence = minConfidence;
    }

    @Transactional
    public void classifyCreator(UUID creatorId) {
        if ("noop".equalsIgnoreCase(provider)) {
            log.warn("No LLM provider configured (drishva.llm.provider=noop) — skipping taxonomy.");
            return;
        }

        List<Video> videos = videoRepository.findByCreatorId(creatorId);
        int classified = 0;
        for (Video video : videos) {
            if (videoTopicRepository.existsByVideoId(video.getId())) {
                continue; // already tagged
            }
            for (Theme theme : classify(video)) {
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
            classified++;
        }
        log.info("Classified {} videos for creator {}", classified, creatorId);
    }

    private List<Theme> classify(Video video) {
        String prompt =
                "Title: " + nullSafe(video.getTitle()) + "\nDescription: " + nullSafe(video.getDescription());
        try {
            LlmClient.LlmResponse response = llmClient.complete(LlmClient.LlmRequest.of(SYSTEM, prompt));
            return parseThemes(response.text(), mapper);
        } catch (Exception e) {
            log.warn("Theme classification failed for video {}: {}", video.getId(), e.toString());
            return List.of();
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

    public record Theme(String label, double confidence) {}
}
