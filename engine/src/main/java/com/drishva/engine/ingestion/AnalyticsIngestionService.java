package com.drishva.engine.ingestion;

import com.drishva.engine.auth.GoogleTokenService;
import com.drishva.engine.workflow.JobService;
import com.drishva.engine.workflow.JobType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports per-video performance metrics (views, watch time, average view %, subscribers) from the
 * YouTube Analytics API into {@code video_stats}.
 *
 * <p>Runs after video metadata is ingested (IMPORT_VIDEOS → IMPORT_ANALYTICS), and enqueues theme
 * classification on completion. Idempotent: keeps one latest stats row per video.
 */
@Service
public class AnalyticsIngestionService {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsIngestionService.class);

    private final GoogleTokenService googleTokenService;
    private final YouTubeAnalyticsClient analyticsClient;
    private final VideoRepository videoRepository;
    private final VideoStatsRepository statsRepository;
    private final JobService jobService;
    private final int lookbackDays;
    private final int maxVideos;

    public AnalyticsIngestionService(
            GoogleTokenService googleTokenService,
            YouTubeAnalyticsClient analyticsClient,
            VideoRepository videoRepository,
            VideoStatsRepository statsRepository,
            JobService jobService,
            @Value("${drishva.ingestion.analytics-lookback-days:365}") int lookbackDays,
            @Value("${drishva.ingestion.max-videos:200}") int maxVideos) {
        this.googleTokenService = googleTokenService;
        this.analyticsClient = analyticsClient;
        this.videoRepository = videoRepository;
        this.statsRepository = statsRepository;
        this.jobService = jobService;
        this.lookbackDays = lookbackDays;
        this.maxVideos = maxVideos;
    }

    @Transactional
    public void importAnalytics(UUID creatorId) {
        String accessToken = googleTokenService.getAccessToken(creatorId);
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(lookbackDays);

        var metrics = analyticsClient.queryVideoMetrics(accessToken, startDate, endDate, maxVideos);
        int updated = 0;
        for (YouTubeAnalyticsClient.VideoMetrics m : metrics) {
            Optional<Video> video =
                    videoRepository.findByCreatorIdAndYoutubeVideoId(creatorId, m.videoId());
            if (video.isEmpty()) {
                continue; // analytics for a video we haven't ingested metadata for
            }
            upsertStats(video.get().getId(), m);
            updated++;
        }
        log.info("Ingested analytics for {} of {} videos (creator {})", updated, metrics.size(), creatorId);

        // Next step in the workflow: classify videos into content themes.
        jobService.enqueue(JobType.CLASSIFY_TOPICS, "{\"creatorId\":\"" + creatorId + "\"}");
    }

    private void upsertStats(UUID videoId, YouTubeAnalyticsClient.VideoMetrics m) {
        VideoStats stats =
                statsRepository.findFirstByVideoIdOrderByCapturedAtDesc(videoId).orElseGet(VideoStats::new);
        stats.setVideoId(videoId);
        stats.setViews(m.views());
        stats.setAvgViewSeconds(m.averageViewDurationSeconds());
        stats.setSubsGained(m.subscribersGained());
        // averageViewPercentage is 0–100 from the API; store as a 0–1 fraction (column is NUMERIC(6,4)).
        stats.setAvgViewPct(
                BigDecimal.valueOf(m.averageViewPercentage() / 100.0).setScale(4, RoundingMode.HALF_UP));
        stats.setCapturedAt(Instant.now());
        statsRepository.save(stats);
    }
}
