package com.drishva.engine.workflow;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    @Query("""
            select j from Job j
            where j.status = com.drishva.engine.workflow.JobStatus.PENDING
              and j.nextRunAt <= :now
            order by j.nextRunAt asc
            """)
    List<Job> findDueJobs(@Param("now") Instant now);
}
