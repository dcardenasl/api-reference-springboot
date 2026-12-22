package com.dcardenasl.apireference.export;

import com.dcardenasl.apireference.common.error.ApiException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates export jobs and serves them back (Annex A.6). A job is visible only to the user who created it or to an
 * admin; anyone else gets the same 404 as for a job that does not exist. Exports are not audited.
 */
@Service
public class ExportService {

    private final JobRepository jobs;
    private final Clock clock;

    public ExportService(JobRepository jobs, Clock clock) {
        this.jobs = jobs;
        this.clock = clock;
    }

    @Transactional
    public JobView create(UUID ownerId, ExportRequest request) {
        ExportRequest filters = request == null ? new ExportRequest(null, null) : request;
        Job job = jobs.save(new Job(ownerId, filters.categoryId(), filters.active(), clock.instant()));
        return JobView.of(job);
    }

    @Transactional(readOnly = true)
    public JobView get(UUID id, UUID actorId, boolean admin) {
        return JobView.of(visible(id, actorId, admin));
    }

    /** The CSV of a succeeded job; 409 while the job is pending, running or failed. */
    @Transactional(readOnly = true)
    public String result(UUID id, UUID actorId, boolean admin) {
        Job job = visible(id, actorId, admin);
        if (job.getStatus() != JobStatus.SUCCEEDED || job.getResult() == null) {
            throw ApiException.conflict("The job has no result yet; its status is "
                    + job.getStatus().value() + ".");
        }
        return job.getResult();
    }

    private Job visible(UUID id, UUID actorId, boolean admin) {
        return jobs.findById(id)
                .filter(job -> admin || job.getOwnerId().equals(actorId))
                .orElseThrow(() -> ApiException.notFound("The job was not found."));
    }
}
