package com.drishva.engine.workflow;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Entry point for the workflow engine: enqueuing, atomic claiming, and completion/retry handling.
 * Other modules depend on this service, never on the repository directly.
 */
@Service
public class JobService {

    private final JobRepository repository;
    private final int maxAttempts;
    private final long backoffSeconds;

    public JobService(
            JobRepository repository,
            @Value("${drishva.workflow.max-attempts:5}") int maxAttempts,
            @Value("${drishva.workflow.backoff-seconds:30}") long backoffSeconds) {
        this.repository = repository;
        this.maxAttempts = maxAttempts;
        this.backoffSeconds = backoffSeconds;
    }

    @Transactional
    public UUID enqueue(JobType type, String payloadJson) {
        Job job = new Job();
        job.setType(type);
        job.setPayload(payloadJson);
        return repository.save(job).getId();
    }

    /** Atomically claim up to {@code limit} due jobs and mark them RUNNING. */
    @Transactional
    public List<Job> claimDue(int limit) {
        List<Job> jobs = repository.claimDue(limit);
        Instant now = Instant.now();
        for (Job job : jobs) {
            job.setStatus(JobStatus.RUNNING);
            job.setUpdatedAt(now);
        }
        return jobs;
    }

    @Transactional
    public void complete(UUID jobId) {
        repository
                .findById(jobId)
                .ifPresent(
                        job -> {
                            job.setStatus(JobStatus.DONE);
                            job.setLastError(null);
                            job.setUpdatedAt(Instant.now());
                        });
    }

    /** Record a failure and either schedule a retry with linear backoff or mark FAILED. */
    @Transactional
    public void fail(UUID jobId, String error) {
        repository
                .findById(jobId)
                .ifPresent(
                        job -> {
                            int attempts = job.getAttempts() + 1;
                            job.setAttempts(attempts);
                            job.setLastError(truncate(error));
                            Instant now = Instant.now();
                            job.setUpdatedAt(now);
                            if (attempts >= maxAttempts) {
                                job.setStatus(JobStatus.FAILED);
                            } else {
                                job.setStatus(JobStatus.PENDING);
                                job.setNextRunAt(now.plus(Duration.ofSeconds(backoffSeconds * attempts)));
                            }
                        });
    }

    private static String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 2000 ? s.substring(0, 2000) : s;
    }
}
