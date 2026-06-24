package com.drishva.engine.ingestion;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Handles {@link JobType#IMPORT_VIDEOS}: imports the creator's videos from their uploads playlist. */
@Component
public class ImportVideosHandler implements JobHandler {

    private final VideoIngestionService videoIngestionService;
    private final ObjectMapper mapper;

    public ImportVideosHandler(VideoIngestionService videoIngestionService, ObjectMapper mapper) {
        this.videoIngestionService = videoIngestionService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.IMPORT_VIDEOS;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        String uploadsPlaylistId = payload.path("uploadsPlaylistId").asText();
        videoIngestionService.importVideos(creatorId, uploadsPlaylistId);
    }
}
