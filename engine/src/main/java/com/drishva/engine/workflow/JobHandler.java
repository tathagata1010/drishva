package com.drishva.engine.workflow;

/**
 * Handles one {@link JobType}. Implementations are Spring beans; the {@link JobScheduler} discovers
 * them and dispatches claimed jobs by type.
 */
public interface JobHandler {

    JobType type();

    /**
     * Process the job. Throwing any exception marks the job for retry (with backoff) until the
     * configured max attempts is reached, after which it is marked FAILED.
     */
    void handle(Job job) throws Exception;
}
