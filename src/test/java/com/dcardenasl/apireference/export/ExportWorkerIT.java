package com.dcardenasl.apireference.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.dcardenasl.apireference.category.Category;
import com.dcardenasl.apireference.category.CategoryRepository;
import com.dcardenasl.apireference.product.Product;
import com.dcardenasl.apireference.product.ProductRepository;
import com.dcardenasl.apireference.product.ProductService;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import com.dcardenasl.apireference.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Slice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Runs against PostgreSQL (Docker): the claim with SKIP LOCKED, the CSV in the table and the stale sweep. */
@Import(ExportWorkerIT.Postgres.class)
@SpringBootTest(
        properties = {"app.jwt-secret=integration-test-secret-of-at-least-32-chars", "app.export.poll-millis=3600000"})
class ExportWorkerIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Postgres {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:19"));
        }
    }

    @Autowired
    ExportWorker worker;

    @Autowired
    JobRepository jobs;

    @Autowired
    UserRepository users;

    @Autowired
    CategoryRepository categories;

    @Autowired
    ProductRepository products;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate tx;

    @Autowired
    ProductService productService;

    @Autowired
    PlatformTransactionManager transactionManager;

    private UUID owner() {
        User user = users.save(new User(UUID.randomUUID() + "@example.com", "Owner", "hash", Role.USER, Instant.now()));
        return user.getId();
    }

    @Test
    void aPendingJobBecomesASucceededJobWithTheExactCsv() {
        Category category = categories.save(new Category("Keyboards-" + UUID.randomUUID(), null, Instant.now()));
        Category other = categories.save(new Category("Mice-" + UUID.randomUUID(), null, Instant.now()));
        Instant t = Instant.parse("2026-12-21T15:04:05Z");
        String sku = "KB-" + UUID.randomUUID().toString().substring(0, 8);
        Product keyboard = products.save(new Product(
                sku, "Mechanical keyboard", "Tenkeyless, \"brown\" switches", 8990, category.getId(), 25, true, t));
        products.save(new Product("MS-" + sku, "Mouse", null, 1500, other.getId(), 3, true, t));
        products.save(new Product("OFF-" + sku, "Old keyboard", null, 100, category.getId(), 0, false, t));
        Job job = jobs.save(new Job(owner(), category.getId(), true, Instant.now()));

        worker.runOnce();

        Job done = jobs.findById(job.getId()).orElseThrow();
        assertThat(done.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(done.getStartedAt()).isNotNull();
        assertThat(done.getFinishedAt()).isNotNull();
        assertThat(done.getResult())
                .isEqualTo(ProductCsv.HEADER + "\r\n" + keyboard.getId() + "," + sku
                        + ",Mechanical keyboard,\"Tenkeyless, \"\"brown\"\" switches\",8990," + category.getId()
                        + ",25,true,2026-12-21T15:04:05Z,2026-12-21T15:04:05Z\r\n");
    }

    private static List<UUID> ids(Slice<Product> slice) {
        return slice.getContent().stream().map(Product::getId).toList();
    }

    @Test
    void deletingARowAlreadyReadNeverSkipsOrRepeatsAProductOnTheNextPage() {
        Category category = categories.save(new Category("Paged-" + UUID.randomUUID(), null, Instant.now()));
        Instant t1 = Instant.parse("2026-12-21T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-21T11:00:00Z");
        String tag = UUID.randomUUID().toString().substring(0, 8);
        List<Product> rows = new ArrayList<>();
        // Two share a created_at so the id tie-break is what orders them.
        rows.add(products.save(new Product("A-" + tag, "A", null, 1, category.getId(), 1, true, t1)));
        rows.add(products.save(new Product("B-" + tag, "B", null, 1, category.getId(), 1, true, t1)));
        rows.add(products.save(new Product("C-" + tag, "C", null, 1, category.getId(), 1, true, t2)));
        rows.add(products.save(new Product("D-" + tag, "D", null, 1, category.getId(), 1, true, t2)));
        rows.add(products.save(new Product("E-" + tag, "E", null, 1, category.getId(), 1, true, t2)));
        // Postgres orders uuids as unsigned bytes, which is the order of their lowercase hex text.
        rows.sort(Comparator.comparing(Product::getCreatedAt)
                .thenComparing(product -> product.getId().toString()));

        Slice<Product> first = productService.listForExport(category.getId(), null, null, 2);
        assertThat(ids(first)).containsExactly(rows.get(0).getId(), rows.get(1).getId());
        assertThat(first.hasNext()).isTrue();

        // A concurrent delete of a row already exported: an offset would now skip rows.get(2).
        products.deleteById(rows.get(0).getId());
        Slice<Product> second = productService.listForExport(category.getId(), null, rows.get(1), 2);
        assertThat(ids(second)).containsExactly(rows.get(2).getId(), rows.get(3).getId());

        // Deleting the cursor row itself must not repeat or skip either.
        products.deleteById(rows.get(3).getId());
        Slice<Product> third = productService.listForExport(category.getId(), null, rows.get(3), 2);
        assertThat(ids(third)).containsExactly(rows.get(4).getId());
        assertThat(third.hasNext()).isFalse();
    }

    @Test
    void aJobLeftPendingBeforeARestartIsCompletedByANewWorkerReadingOnlyTheDatabase() {
        jdbc.update("update jobs set status = 'failed' where status = 'pending'");
        Category category = categories.save(new Category("Restart-" + UUID.randomUUID(), null, Instant.now()));
        String sku = "RS-" + UUID.randomUUID().toString().substring(0, 8);
        products.save(new Product(
                sku, "Survivor", null, 100, category.getId(), 1, true, Instant.parse("2026-12-21T15:04:05Z")));
        // The job exists only as a row: no worker instance ever saw it, as after a process restart.
        Job job =
                jobs.save(new Job(owner(), category.getId(), true, Instant.now().minusSeconds(60)));
        assertThat(jobs.findById(job.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.PENDING);

        ExportWorker restarted = new ExportWorker(jobs, productService, transactionManager, Clock.systemUTC(), 300);
        assertThat(restarted.runOnce()).isEqualTo(1);

        Job done = jobs.findById(job.getId()).orElseThrow();
        assertThat(done.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
        assertThat(done.getResult()).contains(sku).contains("Survivor");
    }

    @Test
    void aClaimSkipsTheRowsLockedByAnotherTransaction() {
        jdbc.update("update jobs set status = 'failed' where status = 'pending'");
        UUID ownerId = owner();
        Job first = jobs.save(new Job(ownerId, null, null, Instant.now().minusSeconds(20)));
        Job second = jobs.save(new Job(ownerId, null, null, Instant.now().minusSeconds(10)));

        Optional<UUID> inner = tx.execute(outer -> {
            Optional<Job> locked = jobs.claimNextPending();
            assertThat(locked).map(Job::getId).contains(first.getId());
            // A second connection sees the first row locked and takes the next one instead of waiting.
            return new TransactionTemplate(tx.getTransactionManager(), withNewTransaction())
                    .execute(s -> jobs.claimNextPending().map(Job::getId));
        });

        assertThat(inner).contains(second.getId());
    }

    private static org.springframework.transaction.support.DefaultTransactionDefinition withNewTransaction() {
        var definition = new org.springframework.transaction.support.DefaultTransactionDefinition();
        definition.setPropagationBehavior(
                org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return definition;
    }

    @Test
    void aJobRunningForTooLongIsFailedAndAFreshOneIsLeftAlone() {
        UUID ownerId = owner();
        Job stale = jobs.save(new Job(ownerId, null, null, Instant.now().minusSeconds(3600)));
        Job fresh = jobs.save(new Job(ownerId, null, null, Instant.now()));
        jdbc.update(
                "update jobs set status = 'running', started_at = now() - interval '1 hour' where id = ?",
                stale.getId());
        jdbc.update("update jobs set status = 'running', started_at = now() where id = ?", fresh.getId());

        worker.runOnce();

        Job failed = jobs.findById(stale.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(JobStatus.FAILED);
        assertThat(failed.getError()).isEqualTo(ExportWorker.STALE_ERROR);
        assertThat(failed.getFinishedAt()).isNotNull();
        assertThat(jobs.findById(fresh.getId()).orElseThrow().getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(failed.getResult()).isNull();
    }
}
