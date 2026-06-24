package com.drishva.engine.memory;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Handles {@link JobType#CLASSIFY_TOPICS}: classifies a creator's videos into content themes. */
@Component
public class ClassifyTopicsHandler implements JobHandler {

    private final TaxonomyService taxonomyService;
    private final ObjectMapper mapper;

    public ClassifyTopicsHandler(TaxonomyService taxonomyService, ObjectMapper mapper) {
        this.taxonomyService = taxonomyService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.CLASSIFY_TOPICS;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        taxonomyService.classifyCreator(creatorId);
    }
}
