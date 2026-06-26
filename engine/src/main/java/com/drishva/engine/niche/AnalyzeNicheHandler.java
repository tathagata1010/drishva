package com.drishva.engine.niche;

import com.drishva.engine.content.ContentEnrichmentService;
import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobService;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Handles {@link JobType#ANALYZE_NICHE}: discovers the creator's niche/competitor signal and pulls
 * transcripts for the creator + top niche videos, then enqueues diagnosis generation. Both steps
 * degrade gracefully, so the chain always proceeds to {@link JobType#GENERATE_DIAGNOSIS}.
 */
@Component
public class AnalyzeNicheHandler implements JobHandler {

    private final NicheIngestionService nicheIngestionService;
    private final ContentEnrichmentService contentEnrichmentService;
    private final JobService jobService;
    private final ObjectMapper mapper;

    public AnalyzeNicheHandler(
            NicheIngestionService nicheIngestionService,
            ContentEnrichmentService contentEnrichmentService,
            JobService jobService,
            ObjectMapper mapper) {
        this.nicheIngestionService = nicheIngestionService;
        this.contentEnrichmentService = contentEnrichmentService;
        this.jobService = jobService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.ANALYZE_NICHE;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        nicheIngestionService.discover(creatorId);
        contentEnrichmentService.enrich(creatorId);
        jobService.enqueue(JobType.GENERATE_DIAGNOSIS, "{\"creatorId\":\"" + creatorId + "\"}");
    }
}
