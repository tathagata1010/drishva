package com.drishva.engine.ingestion;

import com.drishva.engine.auth.GoogleTokenService;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Imports a creator's videos (metadata + statistics) from their uploads playlist.
 *
 * <p>Idempotent: re-runs upsert by (creator, youtube_video_id). Capped at {@code
 * drishva.ingestion.max-videos} to keep quota predictable.
 */
@Service
public class VideoIngestionService {

    private static final Logger log = LoggerFactory.getLogger(VideoIngestionService.class);

    private final GoogleTokenService googleTokenService;
    private final YouTubeDataClient youTubeDataClient;
    private final VideoRepository videoRepository;
    private final int maxVideos;

    public VideoIngestionService(
            GoogleTokenService googleTokenService,
            YouTubeDataClient youTubeDataClient,
            VideoRepository videoRepository,
            @Value("${drishva.ingestion.max-videos:200}") int maxVideos) {
        this.googleTokenService = googleTokenService;
        this.youTubeDataClient = youTubeDataClient;
        this.videoRepository = videoRepository;
        this.maxVideos = maxVideos;
    }

    @Transactional
    public void importVideos(UUID creatorId, String uploadsPlaylistId) {
        String accessToken = googleTokenService.getAccessToken(creatorId);

        List<String> ids =
                youTubeDataClient.listUploadVideoIds(accessToken, uploadsPlaylistId, maxVideos);
        if (ids.isEmpty()) {
            log.info("No videos found for creator {} (playlist {})", creatorId, uploadsPlaylistId);
            return;
        }

        List<YouTubeDataClient.VideoInfo> videos = youTubeDataClient.getVideos(accessToken, ids);
        for (YouTubeDataClient.VideoInfo info : videos) {
            upsert(creatorId, info);
        }
        log.info("Ingested {} videos for creator {}", videos.size(), creatorId);
    }

    private void upsert(UUID creatorId, YouTubeDataClient.VideoInfo info) {
        Video video =
                videoRepository
                        .findByCreatorIdAndYoutubeVideoId(creatorId, info.videoId())
                        .orElseGet(Video::new);
        video.setCreatorId(creatorId);
        video.setYoutubeVideoId(info.videoId());
        video.setTitle(info.title());
        video.setDescription(info.description());
        video.setPublishedAt(info.publishedAt());
        video.setDurationSeconds(info.durationSeconds());
        video.setThumbnailUrl(info.thumbnailUrl());
        video.setRaw(info.raw());
        videoRepository.save(video);
    }
}
