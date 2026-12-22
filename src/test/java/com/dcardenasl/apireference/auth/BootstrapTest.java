package com.dcardenasl.apireference.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.common.AppProperties;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import com.dcardenasl.apireference.user.UserRepository;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;

class BootstrapTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UserRepository users = mock(UserRepository.class);

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(
                users, encoder, new AppProperties("s".repeat(32), 900, 3600, email, password), Clock.systemUTC());
    }

    @Test
    void withNoUsersItCreatesTheAdminFromTheEnvironment() {
        when(users.count()).thenReturn(0L);

        bootstrap("Admin@Example.com", "correct-horse-battery").run(new DefaultApplicationArguments());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        User admin = saved.getValue();
        assertThat(admin.getEmail()).isEqualTo("admin@example.com");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.getPasswordHash()).isNotEqualTo("correct-horse-battery");
        assertThat(encoder.matches("correct-horse-battery", admin.getPasswordHash()))
                .isTrue();
    }

    @Test
    void withExistingUsersItChangesNothing() {
        when(users.count()).thenReturn(3L);

        bootstrap("admin@example.com", "correct-horse-battery").run(new DefaultApplicationArguments());

        verify(users, never()).save(any());
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void withoutEnvironmentValuesItCreatesNothing() {
        when(users.count()).thenReturn(0L);

        bootstrap("", "").run(new DefaultApplicationArguments());
        bootstrap("admin@example.com", "").run(new DefaultApplicationArguments());

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void aConcurrentCreationIsNotAnError() {
        when(users.count()).thenReturn(0L);
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        bootstrap("admin@example.com", "correct-horse-battery").run(new DefaultApplicationArguments());
    }

    // -- JWT_SECRET ----------------------------------------------------------------------------------------------

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(JwtConfig.class);

    @Test
    void aSecretUnder32CharactersStopsTheStartup() {
        runner.withPropertyValues("app.jwt-secret=" + "s".repeat(31)).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("JWT_SECRET must have at least 32");
            assertThat(context.getStartupFailure().toString()).doesNotContain("s".repeat(31));
        });
    }

    @Test
    void anEmptyOrMissingSecretStopsTheStartup() {
        runner.run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("app.jwt-secret=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void aSecretOf32CharactersStarts() {
        runner.withPropertyValues("app.jwt-secret=" + "s".repeat(32)).run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(JwtDecoder.class);
        });
    }
}
