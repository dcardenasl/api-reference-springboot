package com.dcardenasl.apireference.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.audit.AuditEntityType;
import com.dcardenasl.apireference.audit.AuditService;
import com.dcardenasl.apireference.auth.SessionRevoker;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.web.ListQuery;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

class UserServiceTest {

    private static final Instant CREATED = Instant.parse("2026-12-01T10:00:00Z");
    private static final Instant NOW = Instant.parse("2026-12-21T15:04:05Z");
    private static final String PASSWORD = "correct-horse-battery";

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserRepository users;
    private AuditService audit;
    private SessionRevoker sessions;
    private UserService service;
    private User admin;
    private User ana;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        audit = mock(AuditService.class);
        sessions = mock(SessionRevoker.class);
        service = new UserService(users, encoder, audit, sessions, Clock.fixed(NOW, ZoneOffset.UTC));
        admin = new User("admin@example.com", "Admin", encoder.encode(PASSWORD), Role.ADMIN, CREATED);
        ana = new User("ana@example.com", "Ana", encoder.encode(PASSWORD), Role.USER, CREATED);
        for (User u : List.of(admin, ana)) {
            when(users.findById(u.getId())).thenReturn(Optional.of(u));
        }
        when(users.lockActiveAdmins()).thenReturn(List.of(admin));
        when(users.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(users.saveAndFlush(any(User.class))).thenAnswer(call -> call.getArgument(0));
    }

    private static UserRequests.Update update(String email, String name, Role role, Boolean active, String password) {
        return new UserRequests.Update(email, name, role, active, password);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> captured(ArgumentCaptor<Map<String, ?>> captor) {
        return (Map<String, Object>) captor.getValue();
    }

    private void assertConflict(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status().value()).isEqualTo(409));
    }

    // -- last admin -----------------------------------------------------------------------------------------

    @Test
    void demotingDeactivatingOrDeletingTheLastActiveAdminIs409() {
        User actor = new User("actor@example.com", "Actor", "hash", Role.USER, CREATED);
        when(users.lockActiveAdmins()).thenReturn(List.of(admin));
        assertConflict(() -> service.update(actor.getId(), admin.getId(), update(null, null, Role.USER, null, null)));
        assertConflict(() -> service.update(actor.getId(), admin.getId(), update(null, null, null, false, null)));
        assertConflict(() -> service.delete(actor.getId(), admin.getId()));
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isActive()).isTrue();
        verify(users, never()).deleteById(any());
        verifyNoInteractions(audit);
    }

    @Test
    void anAdminCanBeRemovedWhileAnotherActiveAdminRemains() {
        User other = new User("other@example.com", "Other", "hash", Role.ADMIN, CREATED);
        when(users.lockActiveAdmins()).thenReturn(List.of(admin, other));
        service.update(other.getId(), admin.getId(), update(null, null, Role.USER, null, null));
        assertThat(admin.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void theAdminsAreLockedBeforeTheTargetIsRead() {
        service.update(admin.getId(), ana.getId(), update(null, null, Role.USER, null, null));
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(users);
        order.verify(users).lockActiveAdmins();
        order.verify(users).findById(ana.getId());
    }

    // -- transactions ---------------------------------------------------------------------------------------

    @Test
    void everyWriteRunsInATransactionSoItsAuditEntryJoinsIt() throws Exception {
        for (Method method : UserService.class.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isPublic(method.getModifiers())
                    && Set.of("create", "update", "delete", "updateMe").contains(method.getName())) {
                Transactional tx = method.getAnnotation(Transactional.class);
                assertThat(tx).as(method.getName()).isNotNull();
                assertThat(tx.readOnly()).isFalse();
            }
        }
    }

    // -- create -------------------------------------------------------------------------------------------

    @Test
    void createStoresALowercaseEmailAHashedPasswordAndTheUserRoleByDefault() {
        UserView view = service.create(
                admin.getId(), new UserRequests.Create("Bea@Example.COM", "  Bea  ", "another-long-passphrase", null));
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("bea@example.com");
        assertThat(saved.getValue().getName()).isEqualTo("Bea");
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("another-long-passphrase");
        assertThat(encoder.matches("another-long-passphrase", saved.getValue().getPasswordHash()))
                .isTrue();
        assertThat(view.role()).isEqualTo("user");
        assertThat(view.active()).isTrue();
        assertThat(view.createdAt()).isEqualTo(NOW);
    }

    @Test
    void createAuditsTheNewUserWithoutAnyPassword() {
        UserView view = service.create(
                admin.getId(),
                new UserRequests.Create("bea@example.com", "Bea", "another-long-passphrase", Role.ADMIN));
        ArgumentCaptor<Map<String, ?>> fields = ArgumentCaptor.forClass(Map.class);
        verify(audit).recordCreate(eq(admin.getId()), eq(AuditEntityType.USER), eq(view.id()), fields.capture());
        assertThat(captured(fields))
                .containsEntry("email", "bea@example.com")
                .containsEntry("role", "admin")
                .containsEntry("active", true);
        assertThat(captured(fields).keySet()).noneMatch(k -> k.contains("password"));
        assertThat(captured(fields).values()).doesNotContain("another-long-passphrase");
    }

    @Test
    void createWithATakenEmailIsA409AndLeavesNoAuditEntry() {
        when(users.findByEmailIgnoreCase("ANA@example.com")).thenReturn(Optional.of(ana));
        assertConflict(() -> service.create(
                admin.getId(), new UserRequests.Create("ANA@example.com", "Dup", "another-long-passphrase", null)));
        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(audit);
    }

    @Test
    void aRaceOnTheUniqueEmailIndexIsAlsoA409() {
        when(users.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("users_email_lower_uq"));
        assertConflict(() -> service.create(
                admin.getId(), new UserRequests.Create("bea@example.com", "Bea", "another-long-passphrase", null)));
        verifyNoInteractions(audit);
    }

    // -- get / list -----------------------------------------------------------------------------------------

    @Test
    void getReturnsTheUserAndAnUnknownIdIs404() {
        assertThat(service.get(ana.getId()).email()).isEqualTo("ana@example.com");
        assertThatThrownBy(() -> service.get(UUID.randomUUID()))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status().value()).isEqualTo(404));
    }

    @Test
    @SuppressWarnings("unchecked")
    void listMapsTheRowsAndPagesWithTheQuerySort() {
        ListQuery query = ListQuery.parse("2", "10", "email", "an", UserService.SORT_FIELDS, UserService.DEFAULT_SORT);
        when(users.findAll(any(Specification.class), any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ana), query.pageable(), 11));
        var page = service.list(query, new UserFilter(Role.USER, true));
        assertThat(page.getContent()).extracting(UserView::email).containsExactly("ana@example.com");
        assertThat(page.getTotalElements()).isEqualTo(11);
        ArgumentCaptor<org.springframework.data.domain.Pageable> pageable =
                ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
        verify(users).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("email: ASC,id: ASC");
    }

    // -- update ---------------------------------------------------------------------------------------------

    @Test
    void updateChangesTheFieldsStampsUpdatedAtAndAuditsOnlyWhatChanged() {
        UserView view = service.update(
                admin.getId(), ana.getId(), update("ANA.Perez@example.com", "Ana Pérez", Role.ADMIN, null, null));
        assertThat(view.email()).isEqualTo("ana.perez@example.com");
        assertThat(view.name()).isEqualTo("Ana Pérez");
        assertThat(view.role()).isEqualTo("admin");
        assertThat(view.createdAt()).isEqualTo(CREATED);
        assertThat(view.updatedAt()).isEqualTo(NOW);
        ArgumentCaptor<Map<String, ?>> before = ArgumentCaptor.forClass(Map.class);
        ArgumentCaptor<Map<String, ?>> after = ArgumentCaptor.forClass(Map.class);
        verify(audit)
                .recordUpdate(
                        eq(admin.getId()),
                        eq(AuditEntityType.USER),
                        eq(ana.getId()),
                        before.capture(),
                        after.capture());
        assertThat(captured(before)).containsEntry("email", "ana@example.com").containsEntry("role", "user");
        assertThat(captured(after))
                .containsEntry("email", "ana.perez@example.com")
                .containsEntry("role", "admin");
        assertThat(captured(before).keySet()).noneMatch(k -> k.contains("password"));
        assertThat(captured(after).keySet()).noneMatch(k -> k.contains("password"));
    }

    @Test
    void aPlainRenameDoesNotRevokeAnySession() {
        service.update(admin.getId(), ana.getId(), update(null, "Ana B", null, null, null));
        verifyNoInteractions(sessions);
    }

    @Test
    void changingThePasswordHashesItAndRevokesTheRefreshTokens() {
        service.update(admin.getId(), ana.getId(), update(null, null, null, null, "another-long-passphrase"));
        assertThat(encoder.matches("another-long-passphrase", ana.getPasswordHash()))
                .isTrue();
        verify(sessions).revokeAll(ana.getId());
        ArgumentCaptor<Map<String, ?>> after = ArgumentCaptor.forClass(Map.class);
        verify(audit).recordUpdate(any(), any(), eq(ana.getId()), anyMap(), after.capture());
        assertThat(captured(after).values()).doesNotContain("another-long-passphrase");
        assertThat(captured(after).keySet()).noneMatch(k -> k.contains("password"));
    }

    @Test
    void deactivatingAUserRevokesTheirRefreshTokensAndReactivatingDoesNot() {
        service.update(admin.getId(), ana.getId(), update(null, null, null, false, null));
        assertThat(ana.isActive()).isFalse();
        verify(sessions).revokeAll(ana.getId());
        org.mockito.Mockito.clearInvocations(sessions);
        service.update(admin.getId(), ana.getId(), update(null, null, null, true, null));
        assertThat(ana.isActive()).isTrue();
        verifyNoInteractions(sessions);
    }

    @Test
    void anEmailOfAnotherUserIs409ButTheOwnEmailIsFine() {
        when(users.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(admin));
        assertConflict(
                () -> service.update(admin.getId(), ana.getId(), update("admin@example.com", null, null, null, null)));
        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(audit, sessions);

        when(users.findByEmailIgnoreCase("ana@example.com")).thenReturn(Optional.of(ana));
        service.update(admin.getId(), ana.getId(), update("ana@example.com", "Ana C", null, null, null));
        assertThat(ana.getName()).isEqualTo("Ana C");
    }

    @Test
    void updatingAnUnknownUserIs404() {
        assertThatThrownBy(() -> service.update(admin.getId(), UUID.randomUUID(), update(null, "X", null, null, null)))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status().value()).isEqualTo(404));
    }

    // -- self protection ------------------------------------------------------------------------------------

    @Test
    void anAdminCannotDemoteThemselves() {
        assertConflict(() -> service.update(admin.getId(), admin.getId(), update(null, null, Role.USER, null, null)));
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        verify(users, never()).saveAndFlush(any());
        verifyNoInteractions(audit, sessions);
    }

    @Test
    void anAdminCannotDeactivateThemselves() {
        assertConflict(() -> service.update(admin.getId(), admin.getId(), update(null, null, null, false, null)));
        assertThat(admin.isActive()).isTrue();
        verifyNoInteractions(audit, sessions);
    }

    @Test
    void anAdminCannotDeleteThemselves() {
        assertConflict(() -> service.delete(admin.getId(), admin.getId()));
        verify(users, never()).deleteById(any());
        verifyNoInteractions(audit, sessions);
    }

    @Test
    void anAdminMayStillEditTheirOwnNameEmailPasswordAndKeepTheirRole() {
        service.update(
                admin.getId(),
                admin.getId(),
                update("root@example.com", "Root", Role.ADMIN, true, "another-long-passphrase"));
        assertThat(admin.getEmail()).isEqualTo("root@example.com");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        verify(sessions).revokeAll(admin.getId());
    }

    @Test
    void anAdminCanDemoteDeactivateAndDeleteOthers() {
        service.update(admin.getId(), ana.getId(), update(null, null, Role.USER, false, null));
        service.delete(admin.getId(), ana.getId());
        verify(users).deleteById(ana.getId());
    }

    // -- delete ---------------------------------------------------------------------------------------------

    @Test
    void deleteRevokesTheTokensRemovesTheUserAndAuditsItsFields() {
        service.delete(admin.getId(), ana.getId());
        verify(sessions).revokeAll(ana.getId());
        verify(users).deleteById(ana.getId());
        ArgumentCaptor<Map<String, ?>> deleted = ArgumentCaptor.forClass(Map.class);
        verify(audit).recordDelete(eq(admin.getId()), eq(AuditEntityType.USER), eq(ana.getId()), deleted.capture());
        assertThat(captured(deleted)).containsEntry("email", "ana@example.com").containsEntry("name", "Ana");
        assertThat(captured(deleted).keySet()).noneMatch(k -> k.contains("password"));
    }

    @Test
    void deletingAnUnknownUserIs404() {
        assertThatThrownBy(() -> service.delete(admin.getId(), UUID.randomUUID()))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.status().value()).isEqualTo(404));
        verifyNoInteractions(audit, sessions);
    }

    // -- own profile ----------------------------------------------------------------------------------------

    @Test
    void meReturnsTheUserAndAMissingOneIsA401() {
        assertThat(service.me(ana.getId()).id()).isEqualTo(ana.getId());
        assertThatThrownBy(() -> service.me(UUID.randomUUID())).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void updateMeRenamesAndAudits() {
        UserView view = service.updateMe(ana.getId(), new UserRequests.SelfUpdate("Ana Nueva", null, null));
        assertThat(view.name()).isEqualTo("Ana Nueva");
        assertThat(view.updatedAt()).isEqualTo(NOW);
        verify(audit).recordUpdate(eq(ana.getId()), eq(AuditEntityType.USER), eq(ana.getId()), anyMap(), anyMap());
        verifyNoInteractions(sessions);
    }

    @Test
    void aWrongCurrentPasswordIs422OnCurrentPasswordWithInvalidValue() {
        String hash = ana.getPasswordHash();
        assertThatThrownBy(() -> service.updateMe(
                        ana.getId(),
                        new UserRequests.SelfUpdate("Otro", "not-the-password", "another-long-passphrase")))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.status().value()).isEqualTo(422);
                    assertThat(e.problem().errors()).hasSize(1);
                    assertThat(e.problem().errors().get(0).field()).isEqualTo("current_password");
                    assertThat(e.problem().errors().get(0).code()).isEqualTo("invalid_value");
                });
        assertThat(ana.getPasswordHash()).isEqualTo(hash);
        assertThat(ana.getName()).isEqualTo("Ana");
        verifyNoInteractions(audit, sessions);
    }

    @Test
    void theRightCurrentPasswordChangesItAndRevokesTheRefreshTokens() {
        service.updateMe(ana.getId(), new UserRequests.SelfUpdate(null, PASSWORD, "another-long-passphrase"));
        assertThat(encoder.matches("another-long-passphrase", ana.getPasswordHash()))
                .isTrue();
        verify(sessions).revokeAll(ana.getId());
        ArgumentCaptor<Map<String, ?>> after = ArgumentCaptor.forClass(Map.class);
        verify(audit).recordUpdate(eq(ana.getId()), any(), eq(ana.getId()), anyMap(), after.capture());
        assertThat(captured(after).keySet()).noneMatch(k -> k.contains("password"));
    }
}
