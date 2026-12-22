package com.dcardenasl.apireference.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.common.web.ListQuery;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AuditServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");
    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID ENTITY = UUID.randomUUID();

    private final JsonMapper json = JsonMapper.builder().build();
    private AuditEntryRepository repository;
    private AuditService service;

    @BeforeEach
    void setUp() {
        repository = mock(AuditEntryRepository.class);
        service = new AuditService(repository, json, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private AuditEntry saved() {
        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    private JsonNode changesOf(AuditEntry entry) {
        return json.readTree(entry.getChanges());
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return m;
    }

    @Test
    void createHasNullBeforeAndTheCreatedFieldsAfter() {
        service.recordCreate(ACTOR, AuditEntityType.PRODUCT, ENTITY, map("sku", "A-1", "price_cents", 8990));
        AuditEntry entry = saved();
        assertThat(entry.getAction()).isEqualTo("create");
        assertThat(entry.getEntityType()).isEqualTo("product");
        assertThat(entry.getEntityId()).isEqualTo(ENTITY);
        assertThat(entry.getActorId()).isEqualTo(ACTOR);
        assertThat(entry.getOccurredAt()).isEqualTo(NOW);
        JsonNode changes = changesOf(entry);
        assertThat(changes.get("before").isNull()).isTrue();
        assertThat(changes.get("after").get("sku").asString()).isEqualTo("A-1");
        assertThat(changes.get("after").get("price_cents").asInt()).isEqualTo(8990);
    }

    @Test
    void updateKeepsOnlyChangedFieldsWithTheSameKeysInBothSides() {
        Map<String, Object> before = map(
                "name",
                "Mug",
                "price_cents",
                8990,
                "stock",
                3,
                "description",
                null,
                "updated_at",
                "2026-01-01T00:00:00Z");
        Map<String, Object> after = map(
                "name",
                "Mug",
                "price_cents",
                7990,
                "stock",
                3,
                "description",
                "New",
                "updated_at",
                "2026-02-01T00:00:00Z");
        service.recordUpdate(ACTOR, AuditEntityType.PRODUCT, ENTITY, before, after);
        AuditEntry entry = saved();
        assertThat(entry.getAction()).isEqualTo("update");
        JsonNode changes = changesOf(entry);
        assertThat(changes.get("before").propertyNames()).containsExactlyInAnyOrder("price_cents", "description");
        assertThat(changes.get("after").propertyNames()).containsExactlyInAnyOrder("price_cents", "description");
        assertThat(changes.get("before").get("price_cents").asInt()).isEqualTo(8990);
        assertThat(changes.get("after").get("price_cents").asInt()).isEqualTo(7990);
        assertThat(changes.get("before").get("description").isNull()).isTrue();
        assertThat(changes.get("after").get("description").asString()).isEqualTo("New");
    }

    @Test
    void deleteHasTheRemovedFieldsBeforeAndNullAfter() {
        service.recordDelete(ACTOR, AuditEntityType.CATEGORY, ENTITY, map("name", "Mugs", "description", null));
        AuditEntry entry = saved();
        assertThat(entry.getAction()).isEqualTo("delete");
        assertThat(entry.getEntityType()).isEqualTo("category");
        JsonNode changes = changesOf(entry);
        assertThat(changes.get("before").get("name").asString()).isEqualTo("Mugs");
        assertThat(changes.get("after").isNull()).isTrue();
    }

    @Test
    void aPasswordOrItsHashNeverReachesTheEntry() {
        Map<String, Object> user = map(
                "email", "a@example.com",
                "password", "correct-horse-battery",
                "password_hash", "$2a$10$abcdef",
                "passwordHash", "$2a$10$abcdef",
                "new_password", "another-long-password");
        service.recordCreate(ACTOR, AuditEntityType.USER, ENTITY, user);
        service.recordDelete(ACTOR, AuditEntityType.USER, ENTITY, user);
        service.recordUpdate(
                ACTOR, AuditEntityType.USER, ENTITY, map("password_hash", "old"), map("password_hash", "new"));
        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(repository, org.mockito.Mockito.times(3)).save(captor.capture());
        for (AuditEntry entry : captor.getAllValues()) {
            assertThat(entry.getChanges().toLowerCase())
                    .doesNotContain("password", "hash", "correct-horse", "$2a$", "another-long");
        }
        assertThat(changesOf(captor.getAllValues().get(0))
                        .get("after")
                        .get("email")
                        .asString())
                .isEqualTo("a@example.com");
    }

    @Test
    void writesJoinTheCallerTransactionAndNeverStartTheirOwn() throws Exception {
        for (Method m : AuditService.class.getDeclaredMethods()) {
            if (m.getName().startsWith("record")) {
                Transactional tx = m.getAnnotation(Transactional.class);
                assertThat(tx).as(m.getName()).isNotNull();
                assertThat(tx.propagation()).as(m.getName()).isEqualTo(Propagation.MANDATORY);
            }
        }
        assertThat(AuditService.class.getDeclaredMethods())
                .filteredOn(m -> m.getName().startsWith("record"))
                .hasSize(3);
    }

    @Test
    void anEntryTheCallerCannotStoreRollsBackWithTheWrite() {
        when(repository.save(any())).thenThrow(new IllegalStateException("db down"));
        assertThatThrownBy(() -> service.recordCreate(ACTOR, AuditEntityType.USER, ENTITY, map("email", "a@b.c")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anUnknownActorIsStoredAsNull() {
        service.recordCreate(null, AuditEntityType.CATEGORY, ENTITY, map("name", "Mugs"));
        assertThat(saved().getActorId()).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listReadsAPageWithTheRequestedSortAndTurnsRowsIntoViews() {
        AuditEntry row = new AuditEntry(
                NOW,
                ACTOR,
                AuditAction.UPDATE,
                AuditEntityType.PRODUCT,
                ENTITY,
                "{\"before\":{\"price_cents\":8990},\"after\":{\"price_cents\":7990}}");
        when(repository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(row), org.springframework.data.domain.PageRequest.of(0, 20), 1));
        ListQuery query = ListQuery.parse(null, null, null, null, AuditService.SORT_FIELDS, AuditService.DEFAULT_SORT);
        Page<AuditEntryView> page =
                service.list(query, new AuditFilter(AuditEntityType.PRODUCT, null, null, null, null, null));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("occurredAt: DESC,id: ASC");
        AuditEntryView view = page.getContent().get(0);
        assertThat(view.action()).isEqualTo("update");
        assertThat(view.changes().before()).containsEntry("price_cents", 8990);
        assertThat(view.changes().after()).containsEntry("price_cents", 7990);
    }

    @Test
    void findReturnsEmptyForAnUnknownId() {
        when(repository.findById(ENTITY)).thenReturn(Optional.empty());
        assertThat(service.find(ENTITY)).isEmpty();
    }
}
