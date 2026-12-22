package com.dcardenasl.apireference.user;

import static org.assertj.core.api.Assertions.assertThat;

import com.dcardenasl.apireference.auth.AuthService;
import com.dcardenasl.apireference.auth.RefreshToken;
import com.dcardenasl.apireference.auth.RefreshTokenRepository;
import com.dcardenasl.apireference.auth.TokenPair;
import com.dcardenasl.apireference.common.error.ApiException;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Runs against PostgreSQL (Docker): two admins demoting each other at once leave exactly one active admin. */
@Import(LastAdminIT.Postgres.class)
@SpringBootTest(
        properties = {"app.jwt-secret=integration-test-secret-of-at-least-32-chars", "app.export.poll-millis=3600000"})
class LastAdminIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Postgres {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:19"));
        }
    }

    @Autowired
    UserService service;

    @Autowired
    UserRepository users;

    @Autowired
    AuthService auth;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    RefreshTokenRepository refreshTokens;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    EntityManager entityManager;

    @Test
    void twoConcurrentMutualDemotionsLeaveOneAdminAndAnswer409ToTheOther() throws Exception {
        for (User existing : users.findAll()) {
            if (existing.getRole() == Role.ADMIN) {
                existing.changeRole(Role.USER);
                users.save(existing);
            }
        }
        User a = users.save(new User(UUID.randomUUID() + "@example.com", "A", "hash", Role.ADMIN, Instant.now()));
        User b = users.save(new User(UUID.randomUUID() + "@example.com", "B", "hash", Role.ADMIN, Instant.now()));
        CyclicBarrier start = new CyclicBarrier(2);
        UserRequests.Update demote = new UserRequests.Update(null, null, Role.USER, null, null);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            results.add(pool.submit(attempt(start, a, b, demote)));
            results.add(pool.submit(attempt(start, b, a, demote)));
            int ok = 0;
            int conflicts = 0;
            for (Future<Integer> result : results) {
                if (result.get() == 200) {
                    ok++;
                } else {
                    assertThat(result.get()).isEqualTo(409);
                    conflicts++;
                }
            }
            assertThat(ok).isEqualTo(1);
            assertThat(conflicts).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        long activeAdmins = users.findAll().stream()
                .filter(u -> u.getRole() == Role.ADMIN && u.isActive())
                .count();
        assertThat(activeAdmins).isEqualTo(1);
    }

    @Test
    void anAdminRefreshingWhileBeingDemotedNeitherDeadlocksNorFails() throws Exception {
        for (int round = 0; round < 5; round++) {
            Fixture f = fixture();
            UserRequests.Update demote = new UserRequests.Update(null, null, Role.USER, null, null);
            assertRaceIsClean(
                    f, () -> service.update(f.actor().getId(), f.victim().getId(), demote));
        }
    }

    @Test
    void anAdminRefreshingWhileBeingDeletedNeitherDeadlocksNorFails() throws Exception {
        for (int round = 0; round < 5; round++) {
            Fixture f = fixture();
            assertRaceIsClean(
                    f, () -> service.delete(f.actor().getId(), f.victim().getId()));
        }
    }

    /**
     * Deterministic guard for the lock mode: while one transaction holds lockActiveAdmins open, inserting a refresh
     * token for a locked admin (FOR KEY SHARE on the user row) must not wait. With FOR UPDATE it would block until the
     * 3 second lock_timeout and fail. The only waiting is that limit; there are no sleeps.
     */
    @Test
    void insertingARefreshTokenForALockedAdminDoesNotWaitForTheLock() throws Exception {
        Fixture f = fixture();
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> holder = pool.submit(() -> tx.executeWithoutResult(status -> {
                users.lockActiveAdmins();
                locked.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
            assertThat(locked.await(30, TimeUnit.SECONDS)).isTrue();
            Future<?> insert = pool.submit(() -> tx.executeWithoutResult(status -> {
                entityManager
                        .createNativeQuery("set local lock_timeout = '3s'")
                        .executeUpdate();
                Instant now = Instant.now();
                refreshTokens.saveAndFlush(new RefreshToken(
                        f.victim().getId(),
                        UUID.randomUUID(),
                        "a".repeat(64),
                        now,
                        now.plusSeconds(3600)));
            }));
            try {
                insert.get(15, TimeUnit.SECONDS);
            } finally {
                release.countDown();
            }
            holder.get(30, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    private record Fixture(User actor, User victim, String refreshToken) {}

    /** Two active admins (actor, victim) so the change is allowed, and a live refresh token of the victim. */
    private Fixture fixture() {
        for (User existing : users.findAll()) {
            if (existing.getRole() == Role.ADMIN) {
                existing.changeRole(Role.USER);
                users.save(existing);
            }
        }
        User actor =
                users.save(new User(UUID.randomUUID() + "@example.com", "Actor", "hash", Role.ADMIN, Instant.now()));
        User victim = users.save(new User(
                UUID.randomUUID() + "@example.com",
                "Victim",
                encoder.encode("password-123"),
                Role.ADMIN,
                Instant.now()));
        TokenPair pair = auth.login(victim.getEmail(), "password-123");
        return new Fixture(actor, victim, pair.refreshToken());
    }

    /** Runs the refresh and the change at once: each may succeed or answer a 4xx, never a 500 or a deadlock. */
    private void assertRaceIsClean(Fixture f, Runnable change) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> refresh = pool.submit(() -> {
                start.await();
                try {
                    auth.refresh(f.refreshToken());
                    return 200;
                } catch (BadCredentialsException e) {
                    return 401;
                }
            });
            Future<Integer> changed = pool.submit(() -> {
                start.await();
                try {
                    change.run();
                    return 200;
                } catch (ApiException e) {
                    return e.status().value();
                }
            });
            assertThat(refresh.get(30, java.util.concurrent.TimeUnit.SECONDS)).isIn(200, 401);
            assertThat(changed.get(30, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            pool.shutdownNow();
        }
    }

    private Callable<Integer> attempt(CyclicBarrier start, User actor, User target, UserRequests.Update request) {
        return () -> {
            start.await();
            try {
                service.update(actor.getId(), target.getId(), request);
                return 200;
            } catch (ApiException e) {
                return e.status().value();
            }
        };
    }
}
