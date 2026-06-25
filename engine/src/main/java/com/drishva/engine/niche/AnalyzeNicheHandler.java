package com.drishva.engine.niche;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobService;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Handles {@link JobType#ANALYZE_NICHE}: discovers the creator's niche/competitor signal, then
 * enqueues diagnosis generation. Niche discovery degrades gracefully, so the chain always proceeds
 * to {@link JobType#GENERATE_DIAGNOSIS} even if the niche came back empty.
 */
@Component
public class AnalyzeNicheHandler implements JobHandler {

    private final NicheIngestionService nicheIngestionService;
    private final JobService jobService;
    private final ObjectMapper mapper;

    public AnalyzeNicheHandler(
            NicheIngestionService nicheIngestionService, JobService jobService, ObjectMapper mapper) {
        this.nicheIngestionService = nicheIngestionService;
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
        jobService.enqueue(JobType.GENERATE_DIAGNOSIS, "{\"creatorId\":\"" + creatorId + "\"}");
    }
}
