package com.drishva.engine.content;

import com.drishva.engine.auth.GoogleTokenService;
import com.drishva.engine.content.CaptionsClient.Transcript;
import com.drishva.engine.ingestion.Video;
import com.drishva.engine.ingestion.VideoRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Pulls actual spoken content (transcripts) for the creator's OWN videos via the official YouTube
 * Captions API, so the Diagnosis can reason about hooks, structure and substance — not just titles.
 *
 * <p>Competitor/niche videos are intentionally left at description-level: their captions are not
 * downloadable via any API (ownership required). Best-effort and idempotent: caps how many videos it
 * fetches, only fills missing transcripts, and stops cleanly if the creator hasn't granted the
 * force-ssl scope yet (prompting a re-login) instead of burning quota.
 *
 * <p>Future fallback (docs/CREATOR_DIAGNOSIS.md §6): when a video has no downloadable captions, run
 * speech-to-text (e.g. Whisper) on the audio. That needs a provider key and is a separate increment;
 * the storage (plain text + timestamped chunks) is already shaped for it.
 */
@Service
public class ContentEnrichmentService {

    private static final Logger log = LoggerFactory.getLogger(ContentEnrichmentService.class);

    private final CaptionsClient captionsClient;
    private final GoogleTokenService googleTokenService;
    private final VideoRepository videoRepository;
    private final ObjectMapper mapper;
    private final boolean enabled;
    private final int maxCreatorVideos;

    public ContentEnrichmentService(
            CaptionsClient captionsClient,
            GoogleTokenService googleTokenService,
            VideoRepository videoRepository,
            ObjectMapper mapper,
            @Value("${drishva.content.transcripts-enabled:true}") boolean enabled,
            @Value("${drishva.content.max-creator-videos:15}") int maxCreatorVideos) {
        this.captionsClient = captionsClient;
        this.googleTokenService = googleTokenService;
        this.videoRepository = videoRepository;
        this.mapper = mapper;
        this.enabled = enabled;
        this.maxCreatorVideos = maxCreatorVideos;
    }

    public void enrich(UUID creatorId) {
        if (!enabled) {
            log.info("Transcript enrichment disabled — skipping for creator {}", creatorId);
            return;
        }
        String accessToken;
        try {
            accessToken = googleTokenService.getAccessToken(creatorId);
        } catch (RuntimeException e) {
            log.warn("No access token for creator {} — skipping transcripts: {}", creatorId, e.toString());
            return;
        }

        int fetched = 0;
        int attempted = 0;
        for (Video v : videoRepository.findByCreatorId(creatorId)) {
            if (attempted >= maxCreatorVideos) {
                break;
            }
            if (v.getTranscript() != null && !v.getTranscript().isBlank()) {
                continue; // already have it (idempotent)
            }
            attempted++;
            try {
                Optional<Transcript> transcript =
                        captionsClient.fetchTranscript(accessToken, v.getYoutubeVideoId());
                if (transcript.isPresent()) {
                    v.setTranscript(transcript.get().text());
                    v.setTranscriptChunks(mapper.writeValueAsString(transcript.get().chunks()));
                    videoRepository.save(v);
                    fetched++;
                }
            } catch (CaptionsAuthException e) {
                log.warn(
                        "Captions scope not granted for creator {} — re-login required; skipping transcripts",
                        creatorId);
                return; // don't hammer quota on every video
            } catch (Exception e) {
                log.debug("Transcript fetch failed for video {}: {}", v.getYoutubeVideoId(), e.toString());
            }
        }
        log.info(
                "Fetched {} creator transcripts (of {} attempted) for creator {}",
                fetched,
                attempted,
                creatorId);
    }
}
