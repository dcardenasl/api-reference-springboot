package com.dcardenasl.apireference.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.product.Product;
import com.dcardenasl.apireference.product.ProductService;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.PlatformTransactionManager;

class ExportWorkerTest {

    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");
    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID CATEGORY = UUID.randomUUID();

    private final JobRepository jobs = mock(JobRepository.class);
    private final ProductService products = mock(ProductService.class);
    private final ExportWorker worker = new ExportWorker(
            jobs, products, mock(PlatformTransactionManager.class), Clock.fixed(NOW, ZoneOffset.UTC), 300);

    private void productsAre(List<Product> rows) {
        when(products.listForExport(any(), any(), any(), anyInt()))
                .thenAnswer(call -> new SliceImpl<>(rows, PageRequest.of(0, call.getArgument(3)), false));
    }

    private static Product product(String description) {
        return new Product("KB-1", "Keyboard", description, 8990, CATEGORY, 25, true, NOW);
    }

    // -- claim --------------------------------------------------------------------------------------------------

    @Test
    void theClaimQueryLocksTheOldestPendingJobAndSkipsLockedRows() throws Exception {
        Method claim = JobRepository.class.getMethod("claimNextPending");
        String sql = claim.getAnnotation(Query.class).value().toLowerCase();
        assertThat(sql)
                .contains("status = 'pending'")
                .contains("order by created_at")
                .contains("limit 1")
                .contains("for update skip locked");
        assertThat(claim.getAnnotation(Query.class).nativeQuery()).isTrue();
    }

    @Test
    void aTickClaimsAPendingJobMarksItRunningAndStoresTheCsv() {
        Job job = new Job(OWNER, null, null, NOW.minusSeconds(5));
        when(jobs.claimNextPending()).thenReturn(Optional.of(job)).thenReturn(Optional.empty());
        productsAre(List.of(product("Tenkeyless, brown switches")));

        assertThat(worker.runOnce()).isEqualTo(1);

        assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(job.getStartedAt()).isEqualTo(NOW);
        ArgumentCaptor<String> csv = ArgumentCaptor.forClass(String.class);
        verify(jobs).markSucceeded(eq(job.getId()), csv.capture(), eq(NOW));
        assertThat(csv.getValue()).startsWith(ProductCsv.HEADER + "\r\n").contains("\"Tenkeyless, brown switches\"");
        verify(jobs, never()).markFailed(any(), anyString(), any());
    }

    @Test
    void theNextPageStartsAfterTheLastRowOfThePreviousOneNotAtAnOffset() {
        Job job = new Job(OWNER, null, null, NOW);
        when(jobs.claimNextPending()).thenReturn(Optional.of(job)).thenReturn(Optional.empty());
        List<Product> first = new java.util.ArrayList<>();
        for (int i = 0; i < 500; i++) {
            first.add(product("p" + i));
        }
        Product lastOfFirst = first.get(499);
        Product second = product("second");
        when(products.listForExport(any(), any(), eq(null), anyInt()))
                .thenReturn(new SliceImpl<>(first, PageRequest.of(0, 500), true));
        when(products.listForExport(any(), any(), eq(lastOfFirst), anyInt()))
                .thenReturn(new SliceImpl<>(List.of(second), PageRequest.of(0, 500), false));

        worker.runOnce();

        ArgumentCaptor<String> csv = ArgumentCaptor.forClass(String.class);
        verify(jobs).markSucceeded(eq(job.getId()), csv.capture(), eq(NOW));
        assertThat(csv.getValue().split("\r\n")).hasSize(502);
        verify(products).listForExport(any(), any(), eq(lastOfFirst), anyInt());
    }

    @Test
    void aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase() {
        Job job = new Job(OWNER, CATEGORY, true, NOW.minusSeconds(60));
        when(jobs.claimNextPending()).thenReturn(Optional.of(job)).thenReturn(Optional.empty());
        productsAre(List.of(product("after restart")));

        ExportWorker restarted = new ExportWorker(
                jobs, products, mock(PlatformTransactionManager.class), Clock.fixed(NOW, ZoneOffset.UTC), 300);

        assertThat(restarted.runOnce()).isEqualTo(1);

        assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
        verify(products).listForExport(eq(CATEGORY), eq(true), eq(null), anyInt());
        ArgumentCaptor<String> csv = ArgumentCaptor.forClass(String.class);
        verify(jobs).markSucceeded(eq(job.getId()), csv.capture(), eq(NOW));
        assertThat(csv.getValue()).contains("after restart");
    }

    @Test
    void aTickWithNothingPendingDoesNoWork() {
        when(jobs.claimNextPending()).thenReturn(Optional.empty());
        assertThat(worker.runOnce()).isZero();
        verify(jobs, never()).markSucceeded(any(), anyString(), any());
    }

    @Test
    void aFailureWhileWritingMarksTheJobFailedWithoutLeakingDetails() {
        Job job = new Job(OWNER, null, null, NOW);
        when(jobs.claimNextPending()).thenReturn(Optional.of(job)).thenReturn(Optional.empty());
        when(products.listForExport(any(), any(), any(), anyInt())).thenThrow(new IllegalStateException("db"));

        assertThat(worker.runOnce()).isEqualTo(1);

        verify(jobs).markFailed(job.getId(), ExportWorker.FAILED_ERROR, NOW);
        verify(jobs, never()).markSucceeded(any(), anyString(), any());
    }

    // -- stale jobs ---------------------------------------------------------------------------------------------

    @Test
    void everyTickFailsTheJobsRunningLongerThanTheStaleWindow() {
        when(jobs.claimNextPending()).thenReturn(Optional.empty());

        worker.runOnce();

        verify(jobs).failStale(NOW.minus(Duration.ofSeconds(300)), ExportWorker.STALE_ERROR, NOW);
    }

    @Test
    void theStaleQueryOnlyTouchesRunningJobsStartedBeforeTheCutoff() throws Exception {
        String sql = JobRepository.class
                .getMethod("failStale", Instant.class, String.class, Instant.class)
                .getAnnotation(Query.class)
                .value()
                .toLowerCase();
        assertThat(sql)
                .contains("set status = 'failed'")
                .contains("status = 'running'")
                .contains("started_at < :cutoff");
    }

    @Test
    void theWorkerIsScheduled() throws Exception {
        assertThat(ExportWorker.class
                        .getMethod("tick")
                        .isAnnotationPresent(org.springframework.scheduling.annotation.Scheduled.class))
                .isTrue();
    }

    // -- csv (Annex A.6) ----------------------------------------------------------------------------------------

    @Test
    void theCsvHasTheExactHeaderCrlfEndsAndNoBom() {
        String csv = ProductCsv.of(List.of());
        assertThat(csv)
                .isEqualTo("id,sku,name,description,price_cents,category_id,stock,active,created_at,updated_at\r\n");
        assertThat(ProductCsv.bytes(csv)[0]).isEqualTo((byte) 'i');
    }

    @Test
    void aRowFollowsTheColumnOrderWithNullDescriptionEmptyAndBooleansAsWords() {
        Product p = product(null);
        String row = ProductCsv.of(List.of(p)).split("\r\n")[1];
        assertThat(row)
                .isEqualTo(p.getId() + ",KB-1,Keyboard,,8990," + CATEGORY
                        + ",25,true,2026-12-21T15:04:05Z,2026-12-21T15:04:05Z");
    }

    @Test
    void fieldsWithCommasQuotesOrLineBreaksAreQuotedWithDoubledQuotes() {
        assertThat(ProductCsv.field("plain")).isEqualTo("plain");
        assertThat(ProductCsv.field("a,b")).isEqualTo("\"a,b\"");
        assertThat(ProductCsv.field("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(ProductCsv.field("line1\nline2")).isEqualTo("\"line1\nline2\"");
        assertThat(ProductCsv.field("line1\r\nline2")).isEqualTo("\"line1\r\nline2\"");
        assertThat(ProductCsv.field(null)).isEmpty();
    }

    @Test
    void everyRowEndsWithCrlfIncludingTheLast() {
        String csv = ProductCsv.of(List.of(product("a"), product("b")));
        assertThat(csv).endsWith("\r\n");
        assertThat(csv.split("\r\n")).hasSize(3);
    }
}
