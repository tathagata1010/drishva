package com.drishva.engine.workflow;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {

    /**
     * Atomically claim due jobs using {@code FOR UPDATE SKIP LOCKED}, so multiple engine instances
     * never process the same job. Must run within a transaction; the caller flips the returned jobs
     * to RUNNING before the transaction commits. (No {@code @Lock} — the lock is expressed in SQL,
     * and Hibernate disallows {@code @Lock} on native queries.)
     */
    @Query(
            value =
                    """
                    select * from jobs
                    where status = 'PENDING' and next_run_at <= now()
                    order by next_run_at asc
                    limit :limit
                    for update skip locked
                    """,
            nativeQuery = true)
    List<Job> claimDue(@Param("limit") int limit);
}
