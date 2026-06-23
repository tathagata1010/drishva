package com.drishva.engine.workflow;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Polls the jobs table and runs due work.
 *
 * <p>V0 scaffold: claims and logs due jobs. Real per-type handlers (ingestion, taxonomy, diagnosis)
 * are registered in their feature PRs. This poller is what later becomes a Kafka consumer.
 */
@Component
public class JobScheduler {

    private static final Logger log = LoggerFactory.getLogger(JobScheduler.class);

    private final JobRepository repository;

    public JobScheduler(JobRepository repository) {
        this.repository = repository;
    }

    @Scheduled(fixedDelayString = "${drishva.workflow.poll-ms:5000}")
    public void poll() {
        List<Job> due = repository.findDueJobs(Instant.now());
        if (!due.isEmpty()) {
            log.info("Workflow poll: {} due job(s) — handlers not yet registered (V0 scaffold).", due.size());
        }
    }
}
