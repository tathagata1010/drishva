package com.drishva.engine.workflow;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the jobs table, claims due work atomically, and dispatches each job to its {@link
 * JobHandler}. Failures are retried with backoff (see {@link JobService#fail}). This poller is what
 * later becomes a Kafka consumer.
 */
@Component
public class JobScheduler {

    private static final Logger log = LoggerFactory.getLogger(JobScheduler.class);

    private final JobService jobService;
    private final Map<JobType, JobHandler> handlers = new EnumMap<>(JobType.class);
    private final int batchSize;

    public JobScheduler(
            JobService jobService,
            List<JobHandler> handlerBeans,
            @Value("${drishva.workflow.batch-size:5}") int batchSize) {
        this.jobService = jobService;
        this.batchSize = batchSize;
        for (JobHandler handler : handlerBeans) {
            handlers.put(handler.type(), handler);
        }
        log.info("Workflow engine started with handlers for: {}", handlers.keySet());
    }

    @Scheduled(fixedDelayString = "${drishva.workflow.poll-ms:5000}")
    public void poll() {
        List<Job> jobs = jobService.claimDue(batchSize);
        for (Job job : jobs) {
            process(job);
        }
    }

    private void process(Job job) {
        JobHandler handler = handlers.get(job.getType());
        if (handler == null) {
            log.error("No handler registered for job type {} (job {})", job.getType(), job.getId());
            jobService.fail(job.getId(), "No handler for " + job.getType());
            return;
        }
        try {
            log.info("Running job {} ({})", job.getId(), job.getType());
            handler.handle(job);
            jobService.complete(job.getId());
            log.info("Completed job {} ({})", job.getId(), job.getType());
        } catch (Exception e) {
            log.warn("Job {} ({}) failed: {}", job.getId(), job.getType(), e.toString());
            jobService.fail(job.getId(), e.toString());
        }
    }
}
