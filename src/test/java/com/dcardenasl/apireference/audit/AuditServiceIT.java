package com.dcardenasl.apireference.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dcardenasl.apireference.common.web.ListQuery;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Runs against PostgreSQL (Docker): the jsonb round trip, the filters, the sort and the transaction rule. */
@Import(AuditServiceIT.Postgres.class)
@SpringBootTest(properties = "app.jwt-secret=integration-test-secret-of-at-least-32-chars")
class AuditServiceIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Postgres {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:19"));
        }
    }

    @Autowired
    AuditService service;

    @Autowired
    TransactionTemplate tx;

    private static ListQuery query(String sort) {
        return ListQuery.parse("1", "100", sort, null, AuditService.SORT_FIELDS, AuditService.DEFAULT_SORT);
    }

    @Test
    void anEntryRoundTripsThroughJsonbAndFiltersAndSorts() {
        UUID entity = UUID.randomUUID();
        UUID actor = UUID.randomUUID();
        tx.executeWithoutResult(s -> {
            service.recordCreate(actor, AuditEntityType.PRODUCT, entity, Map.of("price_cents", 8990));
            service.recordUpdate(
                    actor, AuditEntityType.PRODUCT, entity, Map.of("price_cents", 8990), Map.of("price_cents", 7990));
            service.recordDelete(actor, AuditEntityType.PRODUCT, entity, Map.of("price_cents", 7990));
        });
        AuditFilter mine = new AuditFilter(AuditEntityType.PRODUCT, entity, actor, null, null, null);
        Page<AuditEntryView> newestFirst = service.list(query(null), mine);
        assertThat(newestFirst.getContent())
                .extracting(AuditEntryView::action)
                .containsExactly("delete", "update", "create");
        Page<AuditEntryView> oldestFirst = service.list(query("occurred_at"), mine);
        assertThat(oldestFirst.getContent())
                .extracting(AuditEntryView::action)
                .containsExactly("create", "update", "delete");
        AuditEntryView update = oldestFirst.getContent().get(1);
        assertThat(update.changes().before()).containsEntry("price_cents", 8990);
        assertThat(update.changes().after()).containsEntry("price_cents", 7990);
        assertThat(oldestFirst.getContent().get(0).changes().before()).isNull();
        assertThat(oldestFirst.getContent().get(2).changes().after()).isNull();
        assertThat(service.find(update.id())).isPresent();

        AuditFilter onlyUpdates = new AuditFilter(
                null,
                entity,
                null,
                AuditAction.UPDATE,
                Instant.EPOCH,
                Instant.now().plusSeconds(60));
        assertThat(service.list(query(null), onlyUpdates).getTotalElements()).isEqualTo(1);
        AuditFilter future =
                new AuditFilter(null, entity, null, null, Instant.now().plusSeconds(3600), null);
        assertThat(service.list(query(null), future).getTotalElements()).isZero();
    }

    @Test
    void aRolledBackWriteLeavesNoEntry() {
        UUID entity = UUID.randomUUID();
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
                    service.recordCreate(null, AuditEntityType.CATEGORY, entity, Map.of("name", "Mugs"));
                    throw new IllegalStateException("the write failed");
                }))
                .isInstanceOf(IllegalStateException.class);
        AuditFilter mine = new AuditFilter(null, entity, null, null, null, null);
        assertThat(service.list(query(null), mine).getTotalElements()).isZero();
    }

    @Test
    void recordingWithoutACallerTransactionIsRefused() {
        assertThatThrownBy(() -> service.recordCreate(null, AuditEntityType.CATEGORY, UUID.randomUUID(), Map.of()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
