package com.dcardenasl.apireference.export;

import java.time.Instant;
import java.util.UUID;

/** The {@code Job} response of Annex A.4. {@code resultUrl} is set only once the job has succeeded. */
public record JobView(
        UUID id,
        String type,
        JobStatus status,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt,
        String error,
        String resultUrl) {

    public static JobView of(Job job) {
        String resultUrl = job.getStatus() == JobStatus.SUCCEEDED ? "/api/v1/jobs/" + job.getId() + "/result" : null;
        return new JobView(
                job.getId(),
                job.getType(),
                job.getStatus(),
                job.getCreatedAt(),
                job.getStartedAt(),
                job.getFinishedAt(),
                job.getError(),
                resultUrl);
    }
}
