package com.dcardenasl.apireference.export;

import com.dcardenasl.apireference.product.Product;
import com.dcardenasl.apireference.product.ProductRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Drains the {@code jobs} queue (SB-D02). Each tick it fails the jobs that have been running too long (a crashed
 * worker leaves them behind), then claims pending jobs one at a time with {@code FOR UPDATE SKIP LOCKED}, writes the
 * CSV and records the outcome. The claim commits before the work starts, so a job is visibly {@code running}.
 */
@Component
public class ExportWorker {

    static final String STALE_ERROR = "The export did not finish in time.";
    static final String FAILED_ERROR = "The export could not be produced.";
    private static final int PAGE_SIZE = 500;
    private static final Logger log = LoggerFactory.getLogger(ExportWorker.class);

    private final JobRepository jobs;
    private final ProductRepository products;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final Duration staleAfter;

    public ExportWorker(
            JobRepository jobs,
            ProductRepository products,
            PlatformTransactionManager transactionManager,
            Clock clock,
            @Value("${app.export.stale-after-seconds:300}") long staleAfterSeconds) {
        this.jobs = jobs;
        this.products = products;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.staleAfter = Duration.ofSeconds(staleAfterSeconds);
    }

    @Scheduled(fixedDelayString = "${app.export.poll-millis:1000}")
    public void tick() {
        try {
            runOnce();
        } catch (RuntimeException unexpected) {
            log.error("Export worker tick failed", unexpected);
        }
    }

    /** Fails stale jobs and processes every pending job; returns how many jobs it processed. */
    int runOnce() {
        failStale();
        int processed = 0;
        Job job;
        while ((job = claim().orElse(null)) != null) {
            process(job);
            processed++;
        }
        return processed;
    }

    private void failStale() {
        Instant now = clock.instant();
        Integer failed = tx.execute(status -> jobs.failStale(now.minus(staleAfter), STALE_ERROR, now));
        if (failed != null && failed > 0) {
            log.warn("Failed {} stale export job(s)", failed);
        }
    }

    private Optional<Job> claim() {
        return tx.execute(status -> {
            Optional<Job> next = jobs.claimNextPending();
            next.ifPresent(job -> job.start(clock.instant()));
            return next;
        });
    }

    private void process(Job job) {
        UUID id = job.getId();
        try {
            String csv = render(job.getFilterCategoryId(), job.getFilterActive());
            tx.executeWithoutResult(status -> jobs.markSucceeded(id, csv, clock.instant()));
        } catch (RuntimeException failure) {
            log.error("Export job {} failed", id, failure);
            tx.executeWithoutResult(status -> jobs.markFailed(id, FAILED_ERROR, clock.instant()));
        }
    }

    private String render(UUID categoryId, Boolean active) {
        StringBuilder out = new StringBuilder();
        ProductCsv.appendHeader(out);
        Specification<Product> filter = matching(categoryId, active);
        Sort order = Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"));
        int page = 0;
        Slice<Product> slice;
        do {
            slice = products.findAll(filter, PageRequest.of(page++, PAGE_SIZE, order));
            ProductCsv.appendRows(out, slice.getContent());
        } while (slice.hasNext());
        return out.toString();
    }

    private static Specification<Product> matching(UUID categoryId, Boolean active) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (categoryId != null) {
                all.add(cb.equal(root.get("categoryId"), categoryId));
            }
            if (active != null) {
                all.add(cb.equal(root.get("active"), active));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }
}
