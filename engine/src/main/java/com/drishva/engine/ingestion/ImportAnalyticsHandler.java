package com.drishva.engine.ingestion;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Handles {@link JobType#IMPORT_ANALYTICS}: imports per-video performance metrics. */
@Component
public class ImportAnalyticsHandler implements JobHandler {

    private final AnalyticsIngestionService analyticsIngestionService;
    private final ObjectMapper mapper;

    public ImportAnalyticsHandler(
            AnalyticsIngestionService analyticsIngestionService, ObjectMapper mapper) {
        this.analyticsIngestionService = analyticsIngestionService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.IMPORT_ANALYTICS;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        analyticsIngestionService.importAnalytics(creatorId);
    }
}
