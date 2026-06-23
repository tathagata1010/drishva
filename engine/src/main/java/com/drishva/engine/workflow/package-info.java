/**
 * workflow — the job/workflow engine: a Postgres-backed queue ({@link
 * com.drishva.engine.workflow.Job}) plus a Spring scheduler poller. Every multi-step feature is
 * modelled as a chain of jobs. This is the seam that later promotes to Kafka.
 */
package com.drishva.engine.workflow;
