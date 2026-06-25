package com.drishva.engine.diagnosis;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Handles {@link JobType#GENERATE_DIAGNOSIS}: produces the creator's Diagnosis from their data. */
@Component
public class GenerateDiagnosisHandler implements JobHandler {

    private final DiagnosisService diagnosisService;
    private final ObjectMapper mapper;

    public GenerateDiagnosisHandler(DiagnosisService diagnosisService, ObjectMapper mapper) {
        this.diagnosisService = diagnosisService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.GENERATE_DIAGNOSIS;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        diagnosisService.generate(creatorId);
    }
}
