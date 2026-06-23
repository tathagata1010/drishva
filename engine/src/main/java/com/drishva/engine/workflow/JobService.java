package com.drishva.engine.workflow;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Entry point for enqueuing background work. Other modules depend on this service, never on the
 * repository directly — keeping the workflow seam clean.
 */
@Service
public class JobService {

    private final JobRepository repository;

    public JobService(JobRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public UUID enqueue(JobType type, String payloadJson) {
        Job job = new Job();
        job.setType(type);
        job.setPayload(payloadJson);
        return repository.save(job).getId();
    }
}
