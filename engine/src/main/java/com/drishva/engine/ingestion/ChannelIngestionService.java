package com.drishva.engine.ingestion;

import com.drishva.engine.auth.CreatorService;
import com.drishva.engine.auth.GoogleTokenService;
import com.drishva.engine.workflow.JobService;
import com.drishva.engine.workflow.JobType;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Imports the creator's channel identity, then enqueues video ingestion.
 *
 * <p>First step of the ingestion workflow (IMPORT_CHANNEL → IMPORT_VIDEOS).
 */
@Service
public class ChannelIngestionService {

    private static final Logger log = LoggerFactory.getLogger(ChannelIngestionService.class);

    private final GoogleTokenService googleTokenService;
    private final YouTubeDataClient youTubeDataClient;
    private final CreatorService creatorService;
    private final JobService jobService;

    public ChannelIngestionService(
            GoogleTokenService googleTokenService,
            YouTubeDataClient youTubeDataClient,
            CreatorService creatorService,
            JobService jobService) {
        this.googleTokenService = googleTokenService;
        this.youTubeDataClient = youTubeDataClient;
        this.creatorService = creatorService;
        this.jobService = jobService;
    }

    public void importChannel(UUID creatorId) {
        String accessToken = googleTokenService.getAccessToken(creatorId);
        Optional<YouTubeDataClient.ChannelInfo> channel = youTubeDataClient.getMyChannel(accessToken);

        if (channel.isEmpty()) {
            log.warn("Creator {} has no YouTube channel — nothing to ingest", creatorId);
            return;
        }

        YouTubeDataClient.ChannelInfo info = channel.get();
        creatorService.updateChannel(creatorId, info.channelId(), info.title());
        log.info("Imported channel '{}' ({}) for creator {}", info.title(), info.channelId(), creatorId);

        if (info.uploadsPlaylistId() != null && !info.uploadsPlaylistId().isBlank()) {
            jobService.enqueue(
                    JobType.IMPORT_VIDEOS,
                    "{\"creatorId\":\""
                            + creatorId
                            + "\",\"uploadsPlaylistId\":\""
                            + info.uploadsPlaylistId()
                            + "\"}");
        }
    }
}
