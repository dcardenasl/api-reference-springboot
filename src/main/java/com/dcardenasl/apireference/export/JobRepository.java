package com.dcardenasl.apireference.export;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {

    /**
     * The oldest pending job, locked for this transaction. {@code SKIP LOCKED} lets several workers claim different
     * jobs without waiting for each other. Must run inside a transaction.
     */
    @Query(
            value =
                    "select * from jobs where status = 'pending' order by created_at, id limit 1 for update skip locked",
            nativeQuery = true)
    Optional<Job> claimNextPending();

    /** Marks the running job as succeeded; 0 rows when it is no longer running (for instance already failed as stale). */
    @Modifying
    @Query(
            value = "update jobs set status = 'succeeded', result = :csv, finished_at = :now"
                    + " where id = :id and status = 'running'",
            nativeQuery = true)
    int markSucceeded(@Param("id") UUID id, @Param("csv") String csv, @Param("now") Instant now);

    /** Marks the running job as failed; 0 rows when it is no longer running. */
    @Modifying
    @Query(
            value = "update jobs set status = 'failed', error = :error, finished_at = :now"
                    + " where id = :id and status = 'running'",
            nativeQuery = true)
    int markFailed(@Param("id") UUID id, @Param("error") String error, @Param("now") Instant now);

    /** Fails every job that has been running since before {@code cutoff}; returns how many. */
    @Modifying
    @Query(
            value = "update jobs set status = 'failed', error = :error, finished_at = :now"
                    + " where status = 'running' and started_at < :cutoff",
            nativeQuery = true)
    int failStale(@Param("cutoff") Instant cutoff, @Param("error") String error, @Param("now") Instant now);
}
