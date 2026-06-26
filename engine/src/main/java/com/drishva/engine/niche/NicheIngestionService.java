package com.drishva.engine.niche;

import com.drishva.engine.auth.Creator;
import com.drishva.engine.auth.CreatorRepository;
import com.drishva.engine.auth.GoogleTokenService;
import com.drishva.engine.memory.Topic;
import com.drishva.engine.memory.TopicRepository;
import com.drishva.engine.niche.YouTubeSearchClient.NicheVideoData;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Discovers the creator's niche/competitor signal and stores it as {@link NicheVideo} rows.
 *
 * <p>Two sources (docs/FEATURES.md §4): YouTube Search on the creator's own top themes
 * ({@code source=search}) and the recent uploads of competitor seed channels listed in the
 * onboarding intent ({@code source=seed}). For each fetched video we compute an outlier ratio
 * (views / niche median). Degrades gracefully: any failed query/seed is logged and skipped so a
 * partial niche (or none) never blocks the Diagnosis.
 */
@Service
public class NicheIngestionService {

    private static final Logger log = LoggerFactory.getLogger(NicheIngestionService.class);

    private final GoogleTokenService googleTokenService;
    private final YouTubeSearchClient searchClient;
    private final CreatorRepository creatorRepository;
    private final TopicRepository topicRepository;
    private final NicheVideoRepository nicheVideoRepository;
    private final ObjectMapper mapper;
    private final boolean enabled;
    private final int maxQueries;
    private final int perQuery;
    private final int seedVideos;

    public NicheIngestionService(
            GoogleTokenService googleTokenService,
            YouTubeSearchClient searchClient,
            CreatorRepository creatorRepository,
            TopicRepository topicRepository,
            NicheVideoRepository nicheVideoRepository,
            ObjectMapper mapper,
            @Value("${drishva.niche.enabled:true}") boolean enabled,
            @Value("${drishva.niche.max-queries:3}") int maxQueries,
            @Value("${drishva.niche.per-query:10}") int perQuery,
            @Value("${drishva.niche.seed-videos:10}") int seedVideos) {
        this.googleTokenService = googleTokenService;
        this.searchClient = searchClient;
        this.creatorRepository = creatorRepository;
        this.topicRepository = topicRepository;
        this.nicheVideoRepository = nicheVideoRepository;
        this.mapper = mapper;
        this.enabled = enabled;
        this.maxQueries = maxQueries;
        this.perQuery = perQuery;
        this.seedVideos = seedVideos;
    }

    @Transactional
    public void discover(UUID creatorId) {
        if (!enabled) {
            log.info("Niche discovery disabled — skipping for creator {}", creatorId);
            return;
        }
        String accessToken = googleTokenService.getAccessToken(creatorId);
        Creator creator = creatorRepository.findById(creatorId).orElse(null);

        // videoId → (source, query) — first source wins so a search hit isn't overwritten by a seed.
        Map<String, String[]> discovered = new LinkedHashMap<>();

        // 1) Search the creator's intent + themes for same-intent successful videos.
        for (String query : discoveryQueries(creator, creatorId)) {
            try {
                for (String id : searchClient.searchVideoIds(accessToken, query, perQuery)) {
                    discovered.putIfAbsent(id, new String[] {"search", query});
                }
            } catch (RuntimeException e) {
                log.warn("Niche search failed for query '{}': {}", query, e.toString());
            }
        }

        // 2) Competitor seed channels from the onboarding intent.
        for (String seed : competitorSeeds(creator)) {
            try {
                searchClient
                        .getUploadsPlaylist(accessToken, seed)
                        .ifPresent(
                                uploads -> {
                                    for (String id :
                                            searchClient.listPlaylistVideoIds(accessToken, uploads, seedVideos)) {
                                        discovered.putIfAbsent(id, new String[] {"seed", seed});
                                    }
                                });
            } catch (RuntimeException e) {
                log.warn("Niche seed fetch failed for '{}': {}", seed, e.toString());
            }
        }

        if (discovered.isEmpty()) {
            log.info("No niche videos discovered for creator {}", creatorId);
            return;
        }

        List<NicheVideoData> data;
        try {
            data = searchClient.getVideoData(accessToken, new ArrayList<>(discovered.keySet()));
        } catch (RuntimeException e) {
            log.warn("Niche video stats fetch failed for creator {}: {}", creatorId, e.toString());
            return;
        }

        double median = medianViews(data);

        // Fresh snapshot each run.
        nicheVideoRepository.deleteByCreatorId(creatorId);
        int saved = 0;
        for (NicheVideoData d : data) {
            String[] origin = discovered.getOrDefault(d.videoId(), new String[] {"search", null});
            NicheVideo nv = new NicheVideo();
            nv.setCreatorId(creatorId);
            nv.setSource(origin[0]);
            nv.setQuery(origin[1]);
            nv.setYoutubeVideoId(d.videoId());
            nv.setChannelId(d.channelId());
            nv.setChannelTitle(d.channelTitle());
            nv.setTitle(d.title());
            nv.setDescription(d.description());
            nv.setPublishedAt(d.publishedAt());
            nv.setDurationSeconds(d.durationSeconds());
            nv.setViews(d.views());
            nv.setLikes(d.likes());
            nv.setComments(d.comments());
            if (median > 0 && d.views() != null) {
                nv.setOutlierRatio(
                        BigDecimal.valueOf(d.views() / median).setScale(2, RoundingMode.HALF_UP));
            }
            nicheVideoRepository.save(nv);
            saved++;
        }
        log.info(
                "Stored {} niche videos for creator {} (median views {})",
                saved,
                creatorId,
                Math.round(median));
    }

    /**
     * Search queries that target the creator's INTENT (stated identity) plus their top themes, so the
     * niche videos we pull are same-intent successes. Falls back to the channel title.
     */
    private List<String> discoveryQueries(Creator creator, UUID creatorId) {
        java.util.LinkedHashSet<String> queries = new java.util.LinkedHashSet<>();

        // Intent-derived query (e.g. "a personal-finance and investing educator").
        if (creator != null && creator.getIntent() != null && !creator.getIntent().isBlank()) {
            try {
                JsonNode intent = mapper.readTree(creator.getIntent());
                addIfText(queries, intent.path("identity"));
                addIfText(queries, intent.path("audienceBelief"));
            } catch (Exception e) {
                log.debug("Could not parse intent for queries: {}", e.toString());
            }
        }

        for (Topic t : topicRepository.findByCreatorId(creatorId)) {
            if (t.getLabel() != null && !t.getLabel().isBlank()) {
                queries.add(t.getLabel());
            }
        }
        if (queries.isEmpty() && creator != null && creator.getChannelTitle() != null) {
            queries.add(creator.getChannelTitle());
        }
        return queries.stream().limit(maxQueries).toList();
    }

    private static void addIfText(java.util.Collection<String> into, JsonNode node) {
        String v = node.asText(null);
        if (v != null && !v.isBlank()) {
            into.add(v.replaceAll("^(a|an|the)\\s+", "").trim());
        }
    }

    /** Competitor channel references from the intent JSON ({@code competitorSeeds: [...]}). */
    private List<String> competitorSeeds(Creator creator) {
        List<String> seeds = new ArrayList<>();
        if (creator == null || creator.getIntent() == null || creator.getIntent().isBlank()) {
            return seeds;
        }
        try {
            JsonNode node = mapper.readTree(creator.getIntent()).path("competitorSeeds");
            if (node.isArray()) {
                for (JsonNode s : node) {
                    String ref = s.asText(null);
                    if (ref != null && !ref.isBlank()) {
                        seeds.add(ref.trim());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Could not parse competitorSeeds from intent: {}", e.toString());
        }
        return seeds;
    }

    static double medianViews(List<NicheVideoData> data) {
        List<Long> views =
                data.stream().map(NicheVideoData::views).filter(v -> v != null).sorted().toList();
        if (views.isEmpty()) {
            return 0;
        }
        int n = views.size();
        return n % 2 == 1
                ? views.get(n / 2)
                : (views.get(n / 2 - 1) + views.get(n / 2)) / 2.0;
    }
}
