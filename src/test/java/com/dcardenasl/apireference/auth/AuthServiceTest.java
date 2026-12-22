package com.dcardenasl.apireference.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.dcardenasl.apireference.common.AppProperties;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import com.dcardenasl.apireference.user.UserRepository;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;

class AuthServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";
    private static final String PASSWORD = "correct-horse-battery";

    /** A clock the test can move forward. */
    private static final class MovableClock extends Clock {
        private Instant now = Instant.now();

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final MovableClock clock = new MovableClock();
    private final List<RefreshToken> store = new ArrayList<>();
    private final SecretKey key = JwtConfig.signingKey(SECRET);
    private UserRepository users;
    private User admin;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        admin = new User("Admin@Example.com", "Admin", encoder.encode(PASSWORD), Role.ADMIN, clock.instant());
        when(users.findByEmailIgnoreCase(anyString()))
                .thenAnswer(inv -> ((String) inv.getArgument(0)).equalsIgnoreCase(admin.getEmail())
                        ? Optional.of(admin)
                        : Optional.empty());
        when(users.findById(admin.getId())).thenReturn(Optional.of(admin));

        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        when(tokens.save(any(RefreshToken.class))).thenAnswer(inv -> {
            RefreshToken t = inv.getArgument(0);
            if (!store.contains(t)) {
                store.add(t);
            }
            return t;
        });
        when(tokens.findByTokenHash(anyString()))
                .thenAnswer(inv -> store.stream()
                        .filter(t -> t.getTokenHash().equals(inv.getArgument(0)))
                        .findFirst());
        when(tokens.revokeFamily(any(UUID.class), any(Instant.class))).thenAnswer(inv -> {
            UUID family = inv.getArgument(0);
            Instant at = inv.getArgument(1);
            store.stream().filter(t -> t.getFamilyId().equals(family)).forEach(t -> t.revoke(at));
            return 0;
        });

        AppProperties props = new AppProperties(SECRET, 900, 604800, "", "");
        AccessTokenIssuer issuer = new AccessTokenIssuer(JwtConfig.encoder(key), props, clock);
        service = new AuthService(users, tokens, encoder, issuer, props, clock);
    }

    private static void assertUnauthorized(Runnable call) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid credentials.");
    }

    // -- login ---------------------------------------------------------------------------------------------------

    @Test
    void loginIssuesAJwtAndAnOpaqueRefreshTokenAndStoresOnlyItsHash() {
        TokenPair pair = service.login("ADMIN@example.com", PASSWORD);

        assertThat(pair.tokenType()).isEqualTo("Bearer");
        assertThat(pair.expiresIn()).isEqualTo(900);
        assertThat(pair.refreshToken()).hasSizeGreaterThanOrEqualTo(32);

        Jwt jwt = JwtConfig.decoder(key).decode(pair.accessToken());
        assertThat(jwt.getSubject()).isEqualTo(admin.getId().toString());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("admin");
        assertThat(jwt.getExpiresAt())
                .isEqualTo(clock.instant().plusSeconds(900).truncatedTo(java.time.temporal.ChronoUnit.SECONDS));

        assertThat(store).hasSize(1);
        RefreshToken stored = store.get(0);
        assertThat(stored.getTokenHash())
                .isEqualTo(AuthService.hash(pair.refreshToken()))
                .hasSize(64)
                .isNotEqualTo(pair.refreshToken())
                .matches("[0-9a-f]{64}");
        assertThat(stored.getExpiresAt()).isEqualTo(clock.instant().plusSeconds(604800));
        assertThat(stored.isRevoked()).isFalse();
    }

    @Test
    void wrongUnknownAndInactiveCredentialsRaiseTheSameError() {
        assertUnauthorized(() -> service.login("admin@example.com", "wrong-password"));
        assertUnauthorized(() -> service.login("nobody@example.com", PASSWORD));
        assertUnauthorized(() -> service.login("admin@example.com", "x".repeat(128)));

        User inactive = mock(User.class);
        when(inactive.isActive()).thenReturn(false);
        when(inactive.getPasswordHash()).thenReturn(encoder.encode(PASSWORD));
        when(users.findByEmailIgnoreCase("off@example.com")).thenReturn(Optional.of(inactive));
        assertUnauthorized(() -> service.login("off@example.com", PASSWORD));
        assertThat(store).isEmpty();
    }

    // -- refresh -------------------------------------------------------------------------------------------------

    @Test
    void refreshRotatesTheTokenWithinTheSameFamily() {
        TokenPair first = service.login("admin@example.com", PASSWORD);
        clock.advance(Duration.ofMinutes(1));
        TokenPair second = service.refresh(first.refreshToken());

        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(second.accessToken()).isNotBlank();
        assertThat(store).hasSize(2);
        assertThat(store.get(0).isRevoked()).isTrue();
        assertThat(store.get(1).isRevoked()).isFalse();
        assertThat(store.get(1).getFamilyId()).isEqualTo(store.get(0).getFamilyId());
        assertThat(store).extracting(RefreshToken::getTokenHash).doesNotContain(second.refreshToken());
    }

    @Test
    void reusingARotatedTokenRevokesTheWholeFamily() {
        TokenPair first = service.login("admin@example.com", PASSWORD);
        TokenPair second = service.refresh(first.refreshToken());

        assertUnauthorized(() -> service.refresh(first.refreshToken()));

        assertThat(store).hasSize(2).allMatch(RefreshToken::isRevoked);
        assertUnauthorized(() -> service.refresh(second.refreshToken()));
    }

    @Test
    void anotherFamilyIsNotAffectedByTheReuse() {
        TokenPair a = service.login("admin@example.com", PASSWORD);
        TokenPair b = service.login("admin@example.com", PASSWORD);
        TokenPair a2 = service.refresh(a.refreshToken());

        assertUnauthorized(() -> service.refresh(a.refreshToken()));

        assertThat(service.refresh(b.refreshToken()).refreshToken()).isNotBlank();
        assertThat(a2.refreshToken()).isNotBlank();
    }

    @Test
    void unknownAndExpiredTokensAre401() {
        assertUnauthorized(() -> service.refresh("never-issued"));

        TokenPair pair = service.login("admin@example.com", PASSWORD);
        clock.advance(Duration.ofSeconds(604800));
        assertUnauthorized(() -> service.refresh(pair.refreshToken()));
    }

    @Test
    void aDeactivatedUserCannotRenewAndTheFamilyIsRevoked() {
        TokenPair pair = service.login("admin@example.com", PASSWORD);
        User off = mock(User.class);
        when(off.isActive()).thenReturn(false);
        when(users.findById(admin.getId())).thenReturn(Optional.of(off));

        assertUnauthorized(() -> service.refresh(pair.refreshToken()));
        assertThat(store).allMatch(RefreshToken::isRevoked);
    }

    @Test
    void aDeletedUserCannotRenew() {
        TokenPair pair = service.login("admin@example.com", PASSWORD);
        when(users.findById(admin.getId())).thenReturn(Optional.empty());

        assertUnauthorized(() -> service.refresh(pair.refreshToken()));
    }

    @Test
    void theRevocationOfAReusedTokenSurvivesTheErrorThatReportsIt() throws Exception {
        Method refresh = AuthService.class.getMethod("refresh", String.class);
        Transactional tx = refresh.getAnnotation(Transactional.class);
        assertThat(tx).isNotNull();
        assertThat(tx.noRollbackFor()).contains(BadCredentialsException.class);
    }

    // -- logout --------------------------------------------------------------------------------------------------

    @Test
    void logoutRevokesTheFamilyAndTheTokenStopsWorking() {
        TokenPair first = service.login("admin@example.com", PASSWORD);
        TokenPair second = service.refresh(first.refreshToken());

        service.logout(second.refreshToken());

        assertThat(store).allMatch(RefreshToken::isRevoked);
        assertUnauthorized(() -> service.refresh(second.refreshToken()));
    }

    @Test
    void logoutWithAnUnknownTokenSucceedsWithoutEffect() {
        TokenPair pair = service.login("admin@example.com", PASSWORD);

        service.logout("never-issued");

        assertThat(store).noneMatch(RefreshToken::isRevoked);
        assertThat(service.refresh(pair.refreshToken()).refreshToken()).isNotBlank();
    }
}
