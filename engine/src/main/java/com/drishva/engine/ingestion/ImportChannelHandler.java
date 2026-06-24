package com.drishva.engine.ingestion;

import com.drishva.engine.workflow.Job;
import com.drishva.engine.workflow.JobHandler;
import com.drishva.engine.workflow.JobType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Handles {@link JobType#IMPORT_CHANNEL}: imports channel identity and enqueues video import. */
@Component
public class ImportChannelHandler implements JobHandler {

    private final ChannelIngestionService channelIngestionService;
    private final ObjectMapper mapper;

    public ImportChannelHandler(ChannelIngestionService channelIngestionService, ObjectMapper mapper) {
        this.channelIngestionService = channelIngestionService;
        this.mapper = mapper;
    }

    @Override
    public JobType type() {
        return JobType.IMPORT_CHANNEL;
    }

    @Override
    public void handle(Job job) throws Exception {
        JsonNode payload = mapper.readTree(job.getPayload());
        UUID creatorId = UUID.fromString(payload.path("creatorId").asText());
        channelIngestionService.importChannel(creatorId);
    }
}
