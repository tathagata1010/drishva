package com.drishva.engine.workflow;

/**
 * Every major feature is a workflow expressed as a chain of jobs. Per-type handlers are registered
 * in their own feature PRs (ingestion, taxonomy, diagnosis, …).
 */
public enum JobType {
    IMPORT_CHANNEL,
    IMPORT_VIDEOS,
    IMPORT_ANALYTICS,
    CLASSIFY_TOPICS,
    ANALYZE_NICHE,
    BUILD_PROFILE,
    GENERATE_DIAGNOSIS
}
