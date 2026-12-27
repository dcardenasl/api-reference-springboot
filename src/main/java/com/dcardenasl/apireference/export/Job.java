package com.dcardenasl.apireference.export;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A row of the {@code jobs} queue table (SB-D02). The CSV of a succeeded export lives in {@code result}. */
@Entity
@Table(name = "jobs")
public class Job {

    public static final String TYPE_PRODUCTS_EXPORT = "products_export";

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Column(nullable = false, updatable = false, length = 20)
    private String type;

    @Convert(converter = JobStatusConverter.class)
    @Column(nullable = false, length = 10)
    private JobStatus status;

    @Column(name = "filter_category_id", updatable = false)
    private UUID filterCategoryId;

    @Column(name = "filter_active", updatable = false)
    private Boolean filterActive;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(columnDefinition = "text")
    private String error;

    @Column(columnDefinition = "text")
    private String result;

    protected Job() {}

    public Job(UUID ownerId, UUID filterCategoryId, Boolean filterActive, Instant now) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.type = TYPE_PRODUCTS_EXPORT;
        this.status = JobStatus.PENDING;
        this.filterCategoryId = filterCategoryId;
        this.filterActive = filterActive;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getType() {
        return type;
    }

    public JobStatus getStatus() {
        return status;
    }

    public UUID getFilterCategoryId() {
        return filterCategoryId;
    }

    public Boolean getFilterActive() {
        return filterActive;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public String getError() {
        return error;
    }

    public String getResult() {
        return result;
    }

    /** The worker took the job: pending to running. */
    public void start(Instant now) {
        this.status = JobStatus.RUNNING;
        this.startedAt = now;
    }
}
