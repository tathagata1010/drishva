package com.drishva.engine.content;

import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.drishva.engine.niche.NicheVideo;
import com.drishva.engine.niche.NicheVideoRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Pulls actual spoken content (transcripts) for the creator's own videos and the top niche outliers,
 * so the Diagnosis can reason about hooks, structure and substance — not just titles. Best-effort:
 * caps how many videos it fetches (quota/latency) and never throws, so a missing transcript simply
 * leaves that video at title/description level.
 */
@Service
public class ContentEnrichmentService {

    private static final Logger log = LoggerFactory.getLogger(ContentEnrichmentService.class);

    private final TranscriptClient transcriptClient;
    private final VideoRepository videoRepository;
    private final NicheVideoRepository nicheVideoRepository;
    private final boolean enabled;
    private final int maxCreatorVideos;
    private final int maxNicheVideos;

    public ContentEnrichmentService(
            TranscriptClient transcriptClient,
            VideoRepository videoRepository,
            NicheVideoRepository nicheVideoRepository,
            @Value("${drishva.content.transcripts-enabled:true}") boolean enabled,
            @Value("${drishva.content.max-creator-videos:15}") int maxCreatorVideos,
            @Value("${drishva.content.max-niche-videos:6}") int maxNicheVideos) {
        this.transcriptClient = transcriptClient;
        this.videoRepository = videoRepository;
        this.nicheVideoRepository = nicheVideoRepository;
        this.enabled = enabled;
        this.maxCreatorVideos = maxCreatorVideos;
        this.maxNicheVideos = maxNicheVideos;
    }

    public void enrich(UUID creatorId) {
        if (!enabled) {
            log.info("Transcript enrichment disabled — skipping for creator {}", creatorId);
            return;
        }
        enrichCreator(creatorId);
        enrichNiche(creatorId);
    }

    private void enrichCreator(UUID creatorId) {
        int fetched = 0;
        int attempted = 0;
        for (Video v : videoRepository.findByCreatorId(creatorId)) {
            if (attempted >= maxCreatorVideos) {
                break;
            }
            if (v.getTranscript() != null && !v.getTranscript().isBlank()) {
                continue; // already have it
            }
            attempted++;
            var transcript = transcriptClient.fetch(v.getYoutubeVideoId());
            if (transcript.isPresent()) {
                v.setTranscript(transcript.get());
                videoRepository.save(v);
                fetched++;
            }
        }
        log.info("Fetched {} creator transcripts (of {} attempted) for creator {}", fetched, attempted, creatorId);
    }

    private void enrichNiche(UUID creatorId) {
        List<NicheVideo> byViews =
                nicheVideoRepository.findByCreatorId(creatorId).stream()
                        .filter(n -> n.getViews() != null)
                        .sorted(Comparator.comparingLong(NicheVideo::getViews).reversed())
                        .limit(maxNicheVideos)
                        .toList();
        int fetched = 0;
        for (NicheVideo n : byViews) {
            if (n.getTranscript() != null && !n.getTranscript().isBlank()) {
                continue;
            }
            var transcript = transcriptClient.fetch(n.getYoutubeVideoId());
            if (transcript.isPresent()) {
                n.setTranscript(transcript.get());
                nicheVideoRepository.save(n);
                fetched++;
            }
        }
        log.info("Fetched {} niche transcripts (of {} top outliers) for creator {}", fetched, byViews.size(), creatorId);
    }
}
