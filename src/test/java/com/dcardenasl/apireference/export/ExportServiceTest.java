package com.dcardenasl.apireference.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.common.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ExportServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID OTHER = UUID.randomUUID();

    private final JobRepository jobs = mock(JobRepository.class);
    private final ExportService service = new ExportService(jobs, Clock.fixed(NOW, ZoneOffset.UTC));

    private Job stored(Job job) {
        when(jobs.findById(job.getId())).thenReturn(Optional.of(job));
        return job;
    }

    @Test
    void createSavesAPendingJobOfTheCallerWithItsFilters() {
        UUID category = UUID.randomUUID();
        when(jobs.save(any(Job.class))).thenAnswer(call -> call.getArgument(0));

        JobView view = service.create(OWNER, new ExportRequest(category, false));

        assertThat(view.status()).isEqualTo(JobStatus.PENDING);
        assertThat(view.type()).isEqualTo("products_export");
        assertThat(view.createdAt()).isEqualTo(NOW);
        assertThat(view.resultUrl()).isNull();
        org.mockito.ArgumentCaptor<Job> saved = org.mockito.ArgumentCaptor.forClass(Job.class);
        org.mockito.Mockito.verify(jobs).save(saved.capture());
        assertThat(saved.getValue().getOwnerId()).isEqualTo(OWNER);
        assertThat(saved.getValue().getFilterCategoryId()).isEqualTo(category);
        assertThat(saved.getValue().getFilterActive()).isFalse();
    }

    @Test
    void aMissingBodyMeansNoFilters() {
        when(jobs.save(any(Job.class))).thenAnswer(call -> call.getArgument(0));
        service.create(OWNER, null);
        org.mockito.ArgumentCaptor<Job> saved = org.mockito.ArgumentCaptor.forClass(Job.class);
        org.mockito.Mockito.verify(jobs).save(saved.capture());
        assertThat(saved.getValue().getFilterCategoryId()).isNull();
        assertThat(saved.getValue().getFilterActive()).isNull();
    }

    @Test
    void aJobIsVisibleToItsOwnerAndToAnAdminOnly() {
        Job job = stored(new Job(OWNER, null, null, NOW));

        assertThat(service.get(job.getId(), OWNER, false).id()).isEqualTo(job.getId());
        assertThat(service.get(job.getId(), OTHER, true).id()).isEqualTo(job.getId());
        assertThatThrownBy(() -> service.get(job.getId(), OTHER, false))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.result(job.getId(), OTHER, false))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void anUnknownJobIsA404() {
        UUID id = UUID.randomUUID();
        when(jobs.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(id, OWNER, true))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void theResultIs409WhilePendingOrRunning() {
        Job job = stored(new Job(OWNER, null, null, NOW));
        assertThatThrownBy(() -> service.result(job.getId(), OWNER, false))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT));
        job.start(NOW);
        assertThatThrownBy(() -> service.result(job.getId(), OWNER, false))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT));
    }
}
